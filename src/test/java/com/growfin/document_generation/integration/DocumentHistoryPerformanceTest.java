package com.growfin.document_generation.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.repository.DocTemplateRepository;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Opt-in 100,000-row history correctness and latency test using an isolated H2 database. */
@EnabledIfSystemProperty(named = "document.performance", matches = "true")
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:document_history_performance_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("local-storage")
class DocumentHistoryPerformanceTest {

    private static final int DOCUMENT_COUNT = 100_000;
    private static final int BATCH_SIZE = 1_000;
    private static final int BENCHMARK_ITERATIONS = 30;
    private static final String DATASET_KEY = "document-history-100k-test-v1";
    private static final String INSERT_DOCUMENT = """
            INSERT INTO documents
                (template_id, request_data, status, file_key, size_bytes, pages,
                 last_error, created_at, finished_at)
            VALUES (?, JSON_OBJECT('performanceDataset', ?, 'sequence', ?), ?, ?, ?, ?, ?, ?, ?)
            """;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DocTemplateRepository templateRepository;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void seedsOneHundredThousandRowsChecksCombinedFiltersAndBenchmarksHistory() throws Exception {
        List<Long> templateIds = createTemplates();
        insertDocuments(templateIds);

        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM documents", Long.class))
                .isEqualTo((long) DOCUMENT_COUNT);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM documents WHERE status = 'READY'", Long.class))
                .isEqualTo(25_000L);

        Long filteredCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM documents WHERE status = 'READY' AND template_id = ?",
                Long.class,
                templateIds.getFirst());
        assertThat(filteredCount).isEqualTo(6_250L);

        String startDate = LocalDate.now().minusDays(300).toString();
        String endDate = LocalDate.now().toString();

        mockMvc.perform(get("/api/documents").param("page", "0").param("size", "50")
                        .param("status", "READY").param("templateId", templateIds.getFirst().toString())
                        .param("startDate", startDate).param("endDate", endDate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.pageSize").value(50))
                .andExpect(jsonPath("$.totalElements").value(6_250))
                .andExpect(jsonPath("$.totalPages").value(125))
                .andExpect(jsonPath("$.content.length()").value(50));

        mockMvc.perform(get("/api/documents").param("page", "1").param("size", "50")
                        .param("status", "READY").param("templateId", templateIds.getFirst().toString())
                        .param("startDate", startDate).param("endDate", endDate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPage").value(1))
                .andExpect(jsonPath("$.content.length()").value(50));

        benchmark("all-history-page-100", "page", "0", "size", "100");
        benchmark("ready-template-date-filter-page-100", "page", "0", "size", "100",
                "status", "READY", "templateId", templateIds.getFirst().toString(),
                "startDate", startDate, "endDate", endDate);
    }

    private List<Long> createTemplates() {
        List<Long> ids = new ArrayList<>(4);
        for (int index = 1; index <= 4; index++) {
            DocTemplate template = templateRepository.saveAndFlush(new DocTemplate(
                    DATASET_KEY + "-template-" + index,
                    TemplateType.INVOICE,
                    "<html><body><p>{{number}}</p></body></html>",
                    "",
                    "{}"));
            ids.add(template.getId());
        }
        return ids;
    }

    private void insertDocuments(List<Long> templateIds) {
        LocalDateTime now = LocalDateTime.now();
        for (int first = 1; first <= DOCUMENT_COUNT; first += BATCH_SIZE) {
            int batchStart = first;
            int batchCount = Math.min(BATCH_SIZE, DOCUMENT_COUNT - first + 1);
            jdbcTemplate.batchUpdate(INSERT_DOCUMENT, new org.springframework.jdbc.core.BatchPreparedStatementSetter() {
                @Override
                public void setValues(java.sql.PreparedStatement statement, int offset) throws java.sql.SQLException {
                    int sequence = batchStart + offset;
                    int statusSlot = (sequence - 1) % 4;
                    DocumentStatus status = DocumentStatus.values()[statusSlot];
                    Long templateId = templateIds.get(((sequence - 1) / 4) % templateIds.size());
                    LocalDateTime createdAt = now.minusMinutes(sequence * 4L);

                    statement.setLong(1, templateId);
                    statement.setString(2, DATASET_KEY);
                    statement.setInt(3, sequence);
                    statement.setString(4, status.name());
                    if (status == DocumentStatus.READY) {
                        statement.setString(5, "performance-seed/v1/document-" + sequence + ".pdf");
                        statement.setLong(6, 12_000L + sequence % 900_000L);
                        statement.setInt(7, 1 + sequence % 12);
                    } else {
                        statement.setNull(5, java.sql.Types.VARCHAR);
                        statement.setNull(6, java.sql.Types.BIGINT);
                        statement.setNull(7, java.sql.Types.INTEGER);
                    }
                    if (status == DocumentStatus.FAILED) {
                        statement.setString(8, "Seeded deterministic rendering failure");
                    } else {
                        statement.setNull(8, java.sql.Types.VARCHAR);
                    }
                    statement.setTimestamp(9, Timestamp.valueOf(createdAt));
                    if (status == DocumentStatus.READY || status == DocumentStatus.FAILED) {
                        statement.setTimestamp(10, Timestamp.valueOf(createdAt.plusMinutes(2)));
                    } else {
                        statement.setNull(10, java.sql.Types.TIMESTAMP);
                    }
                }

                @Override
                public int getBatchSize() {
                    return batchCount;
                }
            });
        }
    }

    private void benchmark(String scenario, String... queryParameters) throws Exception {
        for (int warmup = 0; warmup < 5; warmup++) {
            request(queryParameters);
        }

        List<Long> samples = new ArrayList<>(BENCHMARK_ITERATIONS);
        for (int iteration = 0; iteration < BENCHMARK_ITERATIONS; iteration++) {
            long started = System.nanoTime();
            request(queryParameters);
            samples.add(TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - started));
        }
        Collections.sort(samples);
        double averageMs = samples.stream().mapToLong(Long::longValue).average().orElseThrow() / 1_000.0;
        long p95Micros = samples.get((int) Math.ceil(BENCHMARK_ITERATIONS * 0.95) - 1);
        System.out.printf("PERF_HISTORY scenario=%s rows=%d iterations=%d avgMs=%.3f p95Ms=%.3f%n",
                scenario, DOCUMENT_COUNT, BENCHMARK_ITERATIONS, averageMs, p95Micros / 1_000.0);
    }

    private void request(String... queryParameters) throws Exception {
        mockMvc.perform(get("/api/documents").params(toParameters(queryParameters)))
                .andExpect(status().isOk());
    }

    private org.springframework.util.MultiValueMap<String, String> toParameters(String... entries) {
        org.springframework.util.LinkedMultiValueMap<String, String> parameters = new org.springframework.util.LinkedMultiValueMap<>();
        for (int index = 0; index < entries.length; index += 2) {
            parameters.add(entries[index], entries[index + 1]);
        }
        return parameters;
    }
}
