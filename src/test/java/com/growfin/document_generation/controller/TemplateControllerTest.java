package com.growfin.document_generation.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.growfin.document_generation.dto.DraftTemplatePreviewRequest;
import com.growfin.document_generation.dto.TemplateRequest;
import com.growfin.document_generation.dto.TemplateResponse;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.service.DocumentGenerationService;
import com.growfin.document_generation.service.TemplateService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import tools.jackson.databind.ObjectMapper;

class TemplateControllerTest {
    @Mock private TemplateService templateService;
    @Mock private DocumentGenerationService generationService;
    private TemplateController controller;

    @BeforeEach void setUp() { MockitoAnnotations.openMocks(this); controller = new TemplateController(templateService, generationService); }

    private TemplateResponse response(long id) { return new TemplateResponse(id, "Invoice", TemplateType.INVOICE, "<html/>", "", "{}", LocalDateTime.now(), LocalDateTime.now()); }
    private TemplateRequest request() { return new TemplateRequest("Invoice", TemplateType.INVOICE, "<html/>", "", "{}"); }

    @Test void createReturnsCreatedLocationAndResponse() {
        when(templateService.createTemplate(request())).thenReturn(response(7));
        var result = controller.createTemplate(request());
        assertEquals(HttpStatus.CREATED, result.getStatusCode()); assertEquals("/api/templates/7", result.getHeaders().getLocation().toString());
        assertEquals(7L, result.getBody().id());
    }

    @Test void listsReadsUpdatesAndDeletesTemplates() {
        when(templateService.getAllTemplates()).thenReturn(List.of(response(7)));
        when(templateService.getTemplateById(7L)).thenReturn(response(7));
        when(templateService.updateTemplate(7L, request())).thenReturn(response(7));
        assertEquals(1, controller.getAllTemplates().getBody().size()); assertEquals(7L, controller.getTemplateById(7L).getBody().id());
        assertEquals(HttpStatus.OK, controller.updateTemplate(7L, request()).getStatusCode());
        assertEquals(HttpStatus.NO_CONTENT, controller.deleteTemplate(7L).getStatusCode()); verify(templateService).deleteTemplate(7L);
    }

    @Test void savedAndDraftPreviewReturnPdfHeadersAndBytes() throws Exception {
        byte[] pdf = "%PDF-test".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        when(generationService.generatePdf(7L, "{\"x\":1}")).thenReturn(pdf);
        when(generationService.generateDraftPdf("<html/>", "", "{\"x\":1}")).thenReturn(pdf);
        var mapper = new ObjectMapper();
        var saved = controller.generatePdf(7L, mapper.readTree("{\"x\":1}"));
        var draft = controller.previewDraft(new DraftTemplatePreviewRequest("<html/>", "", mapper.readTree("{\"x\":1}")));
        assertEquals(MediaType.APPLICATION_PDF, saved.getHeaders().getContentType());
        assertEquals("attachment; filename=\"template-7.pdf\"", saved.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
        assertArrayEquals(pdf, saved.getBody()); assertEquals("inline; filename=\"draft-preview.pdf\"", draft.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION));
        assertArrayEquals(pdf, draft.getBody());
    }
}
