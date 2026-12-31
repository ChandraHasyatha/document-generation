package com.growfin.document_generation.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.dto.DocumentTemplateSnapshot;
import com.growfin.document_generation.repository.DocTemplateRepository;
import com.growfin.document_generation.repository.DocumentRepository;
import com.growfin.document_generation.storage.DocumentObjectNotFoundException;
import com.growfin.document_generation.storage.DocumentStorage;
import com.growfin.document_generation.storage.DocumentStorageException;
import com.growfin.document_generation.service.DocumentGenerationService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.http.MediaType;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:document_history_controller_test;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@ActiveProfiles("local-storage")
@AutoConfigureMockMvc
@WithMockUser
class DocumentHistoryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private DocTemplateRepository templateRepository;

    private DocTemplate firstTemplate;
    private DocTemplate secondTemplate;

    private Document readyDocument;

    @MockitoBean
    private DocumentStorage documentStorage;

    @MockitoBean
    private DocumentGenerationService documentGenerationService;

    @BeforeEach
    void setUp() {
        documentRepository.deleteAll();
        templateRepository.deleteAll();
        firstTemplate = templateRepository.saveAndFlush(
                new DocTemplate("History API one", TemplateType.INVOICE, "<p/>", "", "{}"));
        secondTemplate = templateRepository.saveAndFlush(
                new DocTemplate("History API two", TemplateType.INVOICE, "<p/>", "", "{}"));
        readyDocument = save(firstTemplate, DocumentStatus.READY, LocalDateTime.of(2026, 1, 1, 10, 0));
        readyDocument.setFileKey("documents/" + readyDocument.getId() + ".pdf");
        readyDocument.setSizeBytes(15L);
        readyDocument.setPages(1);
        readyDocument.setFinishedAt(LocalDateTime.of(2026, 1, 1, 10, 1));
        readyDocument.setTemplateSnapshot(new DocumentTemplateSnapshot(
                firstTemplate.getId(), 1, "History API one", TemplateType.INVOICE,
                "<h1>Invoice v1</h1>", "h1 { color: black; }", "{}",
                LocalDateTime.of(2026, 1, 1, 9, 0)).toMap());
        documentRepository.save(readyDocument);
        save(firstTemplate, DocumentStatus.QUEUED, LocalDateTime.of(2026, 1, 3, 10, 0));
        Document failed = save(secondTemplate, DocumentStatus.FAILED, LocalDateTime.of(2026, 1, 2, 10, 0));
        failed.setLastError("render failed");
        documentRepository.save(failed);
        documentRepository.flush();
    }

    @Test
    void returnsNewestFirstPaginationAndDoesNotExposeRequestData() throws Exception {
        mockMvc.perform(get("/api/documents").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].status").value("QUEUED"))
                .andExpect(jsonPath("$.content[1].status").value("FAILED"))
                .andExpect(jsonPath("$.content[0].templateId").value(firstTemplate.getId()))
                .andExpect(jsonPath("$.content[0].requestData").doesNotExist())
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.pageSize").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void filtersByStatusAndTemplateAndReturnsEmptyResults() throws Exception {
        mockMvc.perform(get("/api/documents")
                        .param("status", "READY")
                        .param("templateId", firstTemplate.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].status").value("READY"));

        mockMvc.perform(get("/api/documents").param("status", "RENDERING").param("templateId", "99999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void filtersCreatedAtByInclusiveDatesAndCombinesStatusAndTemplateFilters() throws Exception {
        mockMvc.perform(get("/api/documents")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-01-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(2)));

        mockMvc.perform(get("/api/documents")
                        .param("status", "READY")
                        .param("templateId", firstTemplate.getId().toString())
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-01-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(readyDocument.getId()));

        mockMvc.perform(get("/api/documents")
                        .param("startDate", "2026-01-03")
                        .param("endDate", "2026-01-02"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("startDate", "not-a-date"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidPageSizeStatusAndTemplateId() throws Exception {
        mockMvc.perform(get("/api/documents").param("page", "-1"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("size", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("size", "101"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("templateId", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/documents").param("page", "abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getsDocumentDetailsAndReturnsNotFoundForMissingId() throws Exception {
        mockMvc.perform(get("/api/documents/{id}", readyDocument.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(readyDocument.getId()))
                .andExpect(jsonPath("$.templateId").value(firstTemplate.getId()))
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.sizeBytes").value(15))
                .andExpect(jsonPath("$.pages").value(1))
                .andExpect(jsonPath("$.lastError").doesNotExist());

        Document failed = documentRepository.findHistory(DocumentStatus.FAILED, null,
                null, null, org.springframework.data.domain.PageRequest.of(0, 1)).getContent().getFirst();
        mockMvc.perform(get("/api/documents/{id}", failed.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastError").value("render failed"));

        mockMvc.perform(get("/api/documents/{id}", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsHistoricalTemplateSnapshotForDocument() throws Exception {
        mockMvc.perform(get("/api/documents/{id}/template-version", readyDocument.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateId").value(firstTemplate.getId()))
                .andExpect(jsonPath("$.versionNumber").value(1))
                .andExpect(jsonPath("$.name").value("History API one"))
                .andExpect(jsonPath("$.html").value("<h1>Invoice v1</h1>"))
                .andExpect(jsonPath("$.css").value("h1 { color: black; }"));

        mockMvc.perform(get("/api/documents/{id}/template-version", 999999L))
                .andExpect(status().isNotFound());
    }

    @Test
    void draftPdfPreviewRoutesWithoutATemplateIdAndReturnsInlinePdf() throws Exception {
        byte[] pdf = "%PDF-draft".getBytes(StandardCharsets.US_ASCII);
        when(documentGenerationService.generateDraftPdf(
                "<h1>{{number}}</h1>", "h1 {}", "{\"number\":\"DRAFT-1\"}"))
                .thenReturn(pdf);

        mockMvc.perform(post("/api/templates/preview/pdf")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_PDF)
                        .content("{\"html\":\"<h1>{{number}}</h1>\",\"css\":\"h1 {}\","
                                + "\"data\":{\"number\":\"DRAFT-1\"}}"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", containsString("inline")))
                .andExpect(content().bytes(pdf));

        verify(documentGenerationService).generateDraftPdf(
                "<h1>{{number}}</h1>", "h1 {}", "{\"number\":\"DRAFT-1\"}");
    }

    @Test
    void downloadsReadyPdfWithExpectedHeadersAndBytes() throws Exception {
        byte[] pdfBytes = "%PDF-1.7 sample".getBytes(StandardCharsets.US_ASCII);
        when(documentStorage.read(readyDocument.getFileKey())).thenReturn(pdfBytes);

        mockMvc.perform(get("/api/documents/{id}/download", readyDocument.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().longValue("Content-Length", pdfBytes.length))
                .andExpect(header().string("Content-Disposition", containsString("document-" + readyDocument.getId() + ".pdf")))
                .andExpect(content().bytes(pdfBytes));
    }

    @Test
    void rejectsQueuedAndFailedDownloadsWithoutReadingStorage() throws Exception {
        Document queued = documentRepository.findHistory(DocumentStatus.QUEUED, null,
                null, null, org.springframework.data.domain.PageRequest.of(0, 1)).getContent().getFirst();
        Document failed = documentRepository.findHistory(DocumentStatus.FAILED, null,
                null, null, org.springframework.data.domain.PageRequest.of(0, 1)).getContent().getFirst();

        mockMvc.perform(get("/api/documents/{id}/download", queued.getId()))
                .andExpect(status().isConflict());
        mockMvc.perform(get("/api/documents/{id}/download", failed.getId()))
                .andExpect(status().isConflict());
        verify(documentStorage, never()).read(anyString());
    }

    @Test
    void mapsMissingPdfObjectToNotFoundAndStorageOutageToServiceUnavailable() throws Exception {
        when(documentStorage.read(readyDocument.getFileKey()))
                .thenThrow(new DocumentObjectNotFoundException(readyDocument.getFileKey(),
                        new java.nio.file.NoSuchFileException(readyDocument.getFileKey())));
        mockMvc.perform(get("/api/documents/{id}/download", readyDocument.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/documents/{id}/download", 999999L))
                .andExpect(status().isNotFound());

        doThrow(new DocumentStorageException("storage unavailable", new IllegalStateException()))
                .when(documentStorage).read(readyDocument.getFileKey());
        mockMvc.perform(get("/api/documents/{id}/download", readyDocument.getId()))
                .andExpect(status().isServiceUnavailable());
    }

    private Document save(DocTemplate template, DocumentStatus status, LocalDateTime createdAt) {
        Document document = new Document(template, Map.of("private", "input"));
        document.setStatus(status);
        document.setCreatedAt(createdAt);
        return documentRepository.saveAndFlush(document);
    }
}
