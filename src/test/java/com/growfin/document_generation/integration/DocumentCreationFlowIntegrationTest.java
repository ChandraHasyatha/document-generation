package com.growfin.document_generation.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;
import com.growfin.document_generation.dto.DocumentGenerationMessage;
import com.growfin.document_generation.dto.TemplateRequest;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.repository.DocTemplateRepository;
import com.growfin.document_generation.repository.DocTemplateVersionRepository;
import com.growfin.document_generation.repository.DocumentRepository;
import com.growfin.document_generation.service.DocumentCreationService;
import com.growfin.document_generation.service.DocumentGenerationWorker;
import com.growfin.document_generation.service.DocumentGenerationProducer;
import com.growfin.document_generation.service.PdfPageCounter;
import com.growfin.document_generation.service.PdfRenderer;
import com.growfin.document_generation.service.TemplateRenderer;
import com.growfin.document_generation.service.TemplateService;
import com.growfin.document_generation.storage.DocumentStorage;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:document_creation_flow_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@ActiveProfiles("local-storage")
@AutoConfigureMockMvc
class DocumentCreationFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DocumentCreationService documentCreationService;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private DocTemplateRepository templateRepository;

    @Autowired
    private DocTemplateVersionRepository templateVersionRepository;

    @Autowired
    private TemplateService templateService;

    @Autowired
    private DocumentGenerationWorker worker;

    @MockitoBean
    private DocumentGenerationProducer documentGenerationProducer;

    @MockitoBean
    private TemplateRenderer templateRenderer;

    @MockitoBean
    private PdfRenderer pdfRenderer;

    @MockitoBean
    private PdfPageCounter pdfPageCounter;

    @MockitoBean
    private DocumentStorage documentStorage;

    private DocTemplate template;

    @BeforeEach
    void setUp() {
        documentRepository.deleteAll();
        templateRepository.deleteAll();
        var created = templateService.createTemplate(new TemplateRequest(
                "Professional Invoice", TemplateType.INVOICE, "<p>{{number}}</p>", "", "{\"number\":\"SAMPLE\"}"));
        template = templateRepository.findById(created.id()).orElseThrow();
    }

    @Test
    @WithMockUser
    void persistsSnapshotAndWorkerUsesItAfterTemplateIsUpdated() throws Exception {
        Map<String, Object> data = Map.of("number", "INV-101");
        assertThat(template.getCurrentVersionNumber()).isEqualTo(1);
        assertThat(templateVersionRepository.findAllByTemplateIdOrderByVersionNumberDesc(template.getId()))
                .extracting(version -> version.getVersionNumber())
                .containsExactly(1);

        DocumentCreationResponse response = documentCreationService.createDocument(
                new CreateDocumentRequest(template.getId(), data));

        assertThat(response.status()).isEqualTo(DocumentStatus.QUEUED);
        Document stored = documentRepository.findById(response.id()).orElseThrow();
        assertThat(stored.getTemplate().getId()).isEqualTo(template.getId());
        assertThat(stored.getRequestData()).containsEntry("number", "INV-101");
        assertThat(templateVersionRepository.findById(stored.getTemplateVersion().getId()).orElseThrow().getVersionNumber())
                .isEqualTo(1);
        assertThat(stored.getTemplateSnapshot()).containsEntry("html", "<p>{{number}}</p>");
        assertThat(stored.getTemplateSnapshot()).containsEntry("versionNumber", 1);
        assertThat(stored.getStatus()).isEqualTo(DocumentStatus.QUEUED);
        verify(documentGenerationProducer).publish(template.getId(), Map.of("documentId", response.id().toString()));

        templateService.updateTemplate(template.getId(), new TemplateRequest(
                "Professional Invoice", TemplateType.INVOICE, "<h1>New invoice {{number}}</h1>", "h1 {}",
                "{\"number\":\"SAMPLE-2\"}"));
        assertThat(templateVersionRepository.findAllByTemplateIdOrderByVersionNumberDesc(template.getId()))
                .extracting(version -> version.getVersionNumber())
                .containsExactly(2, 1);
        assertThat(templateVersionRepository.findByTemplateIdAndVersionNumber(template.getId(), 1).orElseThrow().getHtml())
                .isEqualTo("<p>{{number}}</p>");
        assertThat(documentRepository.findById(response.id()).orElseThrow().getTemplateSnapshot())
                .containsEntry("html", "<p>{{number}}</p>");
        mockMvc.perform(get("/api/documents/{id}/template-version", response.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateId").value(template.getId()))
                .andExpect(jsonPath("$.versionNumber").value(1))
                .andExpect(jsonPath("$.html").value("<p>{{number}}</p>"))
                .andExpect(jsonPath("$.css").value(""));

        byte[] pdf = "%PDF-original-snapshot".getBytes(StandardCharsets.US_ASCII);
        when(templateRenderer.render("<p>{{number}}</p>", "", "{\"number\":\"INV-101\"}"))
                .thenReturn("<html>original snapshot</html>");
        when(pdfRenderer.renderToPdf("<html>original snapshot</html>")).thenReturn(pdf);
        when(pdfPageCounter.countPages(pdf)).thenReturn(1);
        when(documentStorage.store(response.id(), pdf)).thenReturn("documents/" + response.id() + ".pdf");

        worker.process(new DocumentGenerationMessage(
                UUID.randomUUID(), template.getId(), Instant.now(), Map.of("documentId", response.id().toString())));

        verify(templateRenderer).render("<p>{{number}}</p>", "", "{\"number\":\"INV-101\"}");
        assertThat(documentRepository.findById(response.id()).orElseThrow().getStatus()).isEqualTo(DocumentStatus.READY);
    }
}
