package com.growfin.document_generation.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.growfin.document_generation.dto.*;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.service.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;

class DocumentControllerTest {
    @Mock private DocumentCreationService creation;
    @Mock private DocumentHistoryService history;
    @Mock private DocumentReadService read;
    private DocumentController controller;

    @BeforeEach void setUp() { MockitoAnnotations.openMocks(this); controller = new DocumentController(creation, history, read); }

    @Test void createsDocumentAndReturnsAccepted() {
        var request = new CreateDocumentRequest(3L, Map.of("name", "Ada"));
        var response = new DocumentCreationResponse(12L, DocumentStatus.QUEUED);
        when(creation.createDocument(request)).thenReturn(response);
        assertEquals(HttpStatus.ACCEPTED, controller.createDocument(request).getStatusCode());
        assertEquals(response, controller.createDocument(request).getBody());
    }

    @Test void listsWithAllFiltersAndReadsDetailsSnapshotAndPdf() {
        var page = new DocumentHistoryResponse(List.of(), 2, 5, 0L, 0);
        when(history.findHistory(2, 5, DocumentStatus.READY, 3L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2))).thenReturn(page);
        assertSame(page, controller.getDocuments(2, 5, DocumentStatus.READY, 3L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2)).getBody());
        var details = new DocumentDetailsResponse(9L, 3L, DocumentStatus.READY, LocalDateTime.now(), LocalDateTime.now(), 12L, 1, null);
        when(read.getDetails(9L)).thenReturn(details);
        assertSame(details, controller.getDocumentDetails(9L).getBody());
        var snapshot = new DocumentTemplateSnapshot(3L, 1, "Invoice", com.growfin.document_generation.entity.TemplateType.INVOICE,
                "<html/>", "", "{}", LocalDateTime.now());
        when(read.getTemplateSnapshot(9L)).thenReturn(snapshot);
        assertSame(snapshot, controller.getDocumentTemplateSnapshot(9L).getBody());
        when(read.downloadPdf(9L)).thenReturn(new DocumentPdfDownload(new byte[]{1,2}, "document-9.pdf"));
        var download = controller.downloadDocumentPdf(9L);
        assertEquals(200, download.getStatusCode().value()); assertEquals(2, download.getHeaders().getContentLength());
        assertEquals("application/pdf", download.getHeaders().getContentType().toString());
        assertArrayEquals(new byte[]{1,2}, download.getBody());
    }
}
