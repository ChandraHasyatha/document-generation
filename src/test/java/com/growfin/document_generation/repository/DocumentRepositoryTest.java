package com.growfin.document_generation.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import java.util.Map;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

@DataJpaTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:document_repository_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class DocumentRepositoryTest {

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private DocTemplateRepository docTemplateRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesDocumentWithTemplateAndStructuredRequestData() {
        DocTemplate template = docTemplateRepository.saveAndFlush(
                new DocTemplate("Repository test", TemplateType.INVOICE, "<p>{{number}}</p>", "", "{}"));
        Map<String, Object> requestData = Map.of(
                "number", "INV-42",
                "customer", Map.of("name", "Ada"),
                "items", java.util.List.of(Map.of("description", "Service", "quantity", 2)));

        Document saved = documentRepository.saveAndFlush(new Document(template, requestData));
        entityManager.clear();

        Document reloaded = documentRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getTemplate().getId()).isEqualTo(template.getId());
        assertThat(reloaded.getRequestData()).containsEntry("number", "INV-42");
        assertThat(reloaded.getRequestData().get("customer")).isEqualTo(Map.of("name", "Ada"));
        assertThat(reloaded.getRequestData().get("items")).isEqualTo(
                java.util.List.of(Map.of("description", "Service", "quantity", 2)));
        assertThat(reloaded.getStatus()).isEqualTo(DocumentStatus.QUEUED);
        assertThat(reloaded.getCreatedAt()).isNotNull();
        assertThat(reloaded.getFileKey()).isNull();
        assertThat(reloaded.getFinishedAt()).isNull();
    }
}
