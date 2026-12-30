package com.growfin.document_generation.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.repository.DocTemplateRepository;
import com.growfin.document_generation.repository.DocumentRepository;
import com.growfin.document_generation.service.DocumentCreationService;
import com.growfin.document_generation.service.DocumentGenerationProducer;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:document_creation_flow_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@ActiveProfiles("local-storage")
class DocumentCreationFlowIntegrationTest {

    @Autowired
    private DocumentCreationService documentCreationService;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private DocTemplateRepository templateRepository;

    @MockitoBean
    private DocumentGenerationProducer documentGenerationProducer;

    private DocTemplate template;

    @BeforeEach
    void setUp() {
        documentRepository.deleteAll();
        templateRepository.deleteAll();
        template = templateRepository.saveAndFlush(
                new DocTemplate("Integration invoice", TemplateType.INVOICE, "<p>{{number}}</p>", "", "{}"));
    }

    @Test
    void persistsQueuedDocumentAndPublishesItsDatabaseIdAsMetadata() {
        Map<String, Object> data = Map.of("number", "INV-101");

        DocumentCreationResponse response = documentCreationService.createDocument(
                new CreateDocumentRequest(template.getId(), data));

        assertThat(response.status()).isEqualTo(DocumentStatus.QUEUED);
        Document stored = documentRepository.findById(response.id()).orElseThrow();
        assertThat(stored.getTemplate().getId()).isEqualTo(template.getId());
        assertThat(stored.getRequestData()).containsEntry("number", "INV-101");
        assertThat(stored.getStatus()).isEqualTo(DocumentStatus.QUEUED);
        verify(documentGenerationProducer).publish(template.getId(), Map.of("documentId", response.id().toString()));
    }
}
