package com.growfin.document_generation.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Read-only, opt-in benchmark against the dedicated document_generation_perf MySQL database. */
@EnabledIfSystemProperty(named = "document.performance.mysql", matches = "true")
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://localhost:3306/document_generation_perf",
        "spring.datasource.username=${DOCUMENT_PERF_DB_USERNAME}",
        "spring.datasource.password=${DOCUMENT_PERF_DB_PASSWORD}",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "spring.jpa.hibernate.ddl-auto=none",
        "spring.jpa.generate-ddl=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.listener.direct.auto-startup=false",
        "spring.rabbitmq.dynamic=false"
})
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("local-storage")
class DocumentHistoryMySqlPerformanceTest {

    private static final String DATABASE_NAME = "document_generation_perf";
    private static final String DATASET_KEY = "document-history-100k-v1";
    private static final long EXPECTED_ROWS = 100_000L;
    private static final int WARMUP_REQUESTS = 5;
    private static final int MEASURED_REQUESTS = 30;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void verifiesDedicatedDatasetIndexesAndBenchmarksHistoryReadOnly() throws Exception {
        assertOnlyPerformanceDatabaseIsSelected();
        assertSeedDatasetAndRelationshipsAreIntact();
        assertRequiredIndexesExist();

        long templateId = jdbcTemplate.queryForObject("""
                SELECT template_id
                  FROM documents
                 WHERE seed_key = ? AND status = 'READY'
                 ORDER BY template_id
                 LIMIT 1
                """, Long.class, DATASET_KEY);
        LocalDate minCreatedDate = jdbcTemplate.queryForObject(
                "SELECT DATE(MIN(created_at)) FROM documents WHERE seed_key = ?", LocalDate.class, DATASET_KEY);
        LocalDate maxCreatedDate = jdbcTemplate.queryForObject(
                "SELECT DATE(MAX(created_at)) FROM documents WHERE seed_key = ?", LocalDate.class, DATASET_KEY);
        assertThat(minCreatedDate).isNotNull();
        assertThat(maxCreatedDate).isNotNull();

        String from = minCreatedDate.toString();
        String to = maxCreatedDate.toString();
        assertPlanUsesHistoryIndex("""
                EXPLAIN SELECT id FROM documents
                 ORDER BY created_at DESC LIMIT 100
                """, "idx_documents_created_at");
        assertPlanUsesHistoryIndex("""
                EXPLAIN SELECT id FROM documents
                 WHERE status = 'READY' AND template_id = %d
                   AND created_at >= '%s 00:00:00'
                   AND created_at < '%s 00:00:00' + INTERVAL 1 DAY
                 ORDER BY created_at DESC LIMIT 100
                """.formatted(templateId, from, to), "idx_documents_status_template_created_at");

        benchmark("all-history-page-100", new String[] {"page", "0", "size", "100"});
        benchmark("ready-template-date-filter-page-100", new String[] {
                "page", "0", "size", "100",
                "status", "READY",
                "templateId", Long.toString(templateId),
                "startDate", from,
                "endDate", to
        });

        long countAfter = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM documents WHERE seed_key = ?", Long.class, DATASET_KEY);
        assertThat(countAfter).isEqualTo(EXPECTED_ROWS);
    }

    private void assertOnlyPerformanceDatabaseIsSelected() {
        String actualDatabase = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        assertThat(actualDatabase)
                .as("benchmark must only connect to its dedicated performance database")
                .isEqualTo(DATABASE_NAME);
    }

    private void assertSeedDatasetAndRelationshipsAreIntact() {
        long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM documents WHERE seed_key = ?", Long.class, DATASET_KEY);
        assertThat(count).as("expected pre-existing performance dataset row count").isEqualTo(EXPECTED_ROWS);

        long invalidRelations = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM documents d
                  LEFT JOIN doc_templates t ON t.id = d.template_id
                  LEFT JOIN doc_template_versions v ON v.id = d.template_version_id
                 WHERE d.seed_key = ?
                   AND (t.id IS NULL OR v.id IS NULL OR v.template_id <> d.template_id)
                """, Long.class, DATASET_KEY);
        assertThat(invalidRelations).as("every seeded row must retain its template and version relationship")
                .isZero();
    }

    private void assertRequiredIndexesExist() {
        List<String> indexes = jdbcTemplate.query("SHOW INDEX FROM documents", (row, rowNumber) ->
                row.getString("Key_name"));
        assertThat(indexes).contains(
                "idx_documents_created_at",
                "idx_documents_status_created_at",
                "idx_documents_template_created_at",
                "idx_documents_status_template_created_at");
    }

    private void assertPlanUsesHistoryIndex(String explainSql, String expectedIndex) {
        Map<String, Object> plan = jdbcTemplate.queryForMap(explainSql);
        String selectedIndex = (String) plan.get("key");
        System.out.printf("PERF_MYSQL_EXPLAIN expectedIndex=%s selectedIndex=%s%n", expectedIndex, selectedIndex);
        assertThat(selectedIndex).as("MySQL EXPLAIN selected index for history query").isEqualTo(expectedIndex);
    }

    private void benchmark(String scenario, String[] queryParameters) throws Exception {
        for (int index = 0; index < WARMUP_REQUESTS; index++) {
            request(queryParameters);
        }

        List<Long> samplesMicros = new ArrayList<>(MEASURED_REQUESTS);
        for (int index = 0; index < MEASURED_REQUESTS; index++) {
            long started = System.nanoTime();
            request(queryParameters);
            samplesMicros.add(TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - started));
        }
        Collections.sort(samplesMicros);
        double averageMs = samplesMicros.stream().mapToLong(Long::longValue).average().orElseThrow() / 1_000.0;
        long p95Micros = samplesMicros.get((int) Math.ceil(MEASURED_REQUESTS * 0.95) - 1);
        System.out.printf(
                "PERF_MYSQL scenario=%s datasetRows=%d warmups=%d measured=%d avgMs=%.3f p95Ms=%.3f%n",
                scenario, EXPECTED_ROWS, WARMUP_REQUESTS, MEASURED_REQUESTS, averageMs, p95Micros / 1_000.0);
    }

    private void request(String[] queryParameters) throws Exception {
        org.springframework.util.LinkedMultiValueMap<String, String> parameters =
                new org.springframework.util.LinkedMultiValueMap<>();
        for (int index = 0; index < queryParameters.length; index += 2) {
            parameters.add(queryParameters[index], queryParameters[index + 1]);
        }
        mockMvc.perform(get("/api/documents").params(parameters)).andExpect(status().isOk());
    }
}
