package com.growfin.document_generation.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import java.util.Map;
import java.time.LocalDateTime;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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

    @Test
    void findsHistoryWithOptionalFiltersPaginationAndNewestFirstOrdering() {
        DocTemplate firstTemplate = docTemplateRepository.saveAndFlush(
                new DocTemplate("History one", TemplateType.INVOICE, "<p/>", "", "{}"));
        DocTemplate secondTemplate = docTemplateRepository.saveAndFlush(
                new DocTemplate("History two", TemplateType.INVOICE, "<p/>", "", "{}"));
        Document older = documentRepository.save(new Document(firstTemplate, Map.of("n", 1)));
        older.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        older.setStatus(DocumentStatus.READY);
        documentRepository.save(older);
        Document newest = documentRepository.save(new Document(firstTemplate, Map.of("n", 2)));
        newest.setCreatedAt(LocalDateTime.of(2026, 1, 2, 10, 0));
        newest.setStatus(DocumentStatus.READY);
        documentRepository.save(newest);
        Document otherTemplate = documentRepository.save(new Document(secondTemplate, Map.of("n", 3)));
        otherTemplate.setCreatedAt(LocalDateTime.of(2026, 1, 3, 10, 0));
        otherTemplate.setStatus(DocumentStatus.FAILED);
        documentRepository.saveAndFlush(otherTemplate);

        var all = documentRepository.findHistory(null, null,
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "createdAt")));
        var filtered = documentRepository.findHistory(DocumentStatus.READY, firstTemplate.getId(),
                PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(all.getContent()).extracting(Document::getId)
                .containsExactly(otherTemplate.getId(), newest.getId());
        assertThat(all.getTotalElements()).isEqualTo(3);
        assertThat(all.getTotalPages()).isEqualTo(2);
        assertThat(filtered.getContent()).extracting(Document::getId).containsExactly(newest.getId());
        assertThat(filtered.getTotalElements()).isEqualTo(2);
    }

    @Test
    void historyQueryReturnsEmptyPageWhenNoDocumentsMatch() {
        var result = documentRepository.findHistory(DocumentStatus.FAILED, 9999L, PageRequest.of(0, 10));
        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        assertThat(result.getTotalPages()).isZero();
    }
}
