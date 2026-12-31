package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.dto.DocumentDetailsResponse;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.exception.DocumentFileNotFoundException;
import com.growfin.document_generation.exception.DocumentNotFoundException;
import com.growfin.document_generation.exception.DocumentNotReadyException;
import com.growfin.document_generation.exception.DocumentTemplateSnapshotNotFoundException;
import com.growfin.document_generation.repository.DocumentRepository;
import com.growfin.document_generation.storage.DocumentObjectNotFoundException;
import com.growfin.document_generation.storage.DocumentStorage;
import com.growfin.document_generation.storage.DocumentStorageException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentReadServiceImplTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private DocumentStorage documentStorage;

    private DocumentReadServiceImpl service;
    private Document document;

    @BeforeEach
    void setUp() {
        service = new DocumentReadServiceImpl(documentRepository, documentStorage);
        DocTemplate template = new DocTemplate("Invoice", TemplateType.INVOICE, "<p/>", "", "{}");
        template.setId(12L);
        document = new Document(template, Map.of("number", "INV-12"));
        document.setId(34L);
        document.setCreatedAt(LocalDateTime.of(2026, 1, 2, 3, 4));
        document.setStatus(DocumentStatus.READY);
        document.setFileKey("documents/34.pdf");
    }

    @Test
    void returnsDocumentDetailsAndHistoricalTemplateSnapshot() {
        givenDocumentFound();
        LocalDateTime finishedAt = LocalDateTime.of(2026, 1, 2, 3, 5);
        document.setFinishedAt(finishedAt);
        document.setSizeBytes(2048L);
        document.setPages(2);
        document.setLastError(null);
        document.setTemplateSnapshot(Map.of(
                "templateId", 12L,
                "versionNumber", 3,
                "name", "Invoice",
                "type", "INVOICE",
                "html", "<h1>{{number}}</h1>",
                "css", "h1 {}",
                "sampleData", "{}",
                "capturedAt", "2026-01-02T03:03:00"));

        DocumentDetailsResponse details = service.getDetails(34L);
        var snapshot = service.getTemplateSnapshot(34L);

        assertEquals(34L, details.id());
        assertEquals(12L, details.templateId());
        assertEquals(DocumentStatus.READY, details.status());
        assertEquals(finishedAt, details.finishedAt());
        assertEquals(2048L, details.sizeBytes());
        assertEquals(2, details.pages());
        assertEquals(3, snapshot.versionNumber());
        assertEquals("<h1>{{number}}</h1>", snapshot.html());
        assertEquals("2026-01-02T03:03", snapshot.capturedAt().toString());
    }

    @Test
    void rejectsInvalidAndMissingDocumentIds() {
        assertThrows(DocumentNotFoundException.class, () -> service.getDetails(null));
        assertThrows(DocumentNotFoundException.class, () -> service.getTemplateSnapshot(0L));
        when(documentRepository.findWithTemplateById(99L)).thenReturn(Optional.empty());
        assertThrows(DocumentNotFoundException.class, () -> service.getDetails(99L));
        verify(documentRepository, never()).findWithTemplateById(0L);
    }

    @Test
    void rejectsMissingHistoricalSnapshot() {
        givenDocumentFound();
        assertThrows(DocumentTemplateSnapshotNotFoundException.class, () -> service.getTemplateSnapshot(34L));
    }

    @Test
    void downloadsReadyPdfBytesWithStableFilename() {
        givenDocumentFound();
        byte[] pdf = "%PDF-1.7 unit-test".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        when(documentStorage.read("documents/34.pdf")).thenReturn(pdf);

        var result = service.downloadPdf(34L);

        assertArrayEquals(pdf, result.content());
        assertEquals("document-34.pdf", result.filename());
        verify(documentStorage).read("documents/34.pdf");
    }

    @Test
    void rejectsNonReadyDocumentsAndMissingFileKeysBeforeReadingStorage() {
        givenDocumentFound();
        document.setStatus(DocumentStatus.QUEUED);
        assertThrows(DocumentNotReadyException.class, () -> service.downloadPdf(34L));

        document.setStatus(DocumentStatus.READY);
        document.setFileKey(null);
        assertThrows(DocumentFileNotFoundException.class, () -> service.downloadPdf(34L));
        document.setFileKey("  ");
        assertThrows(DocumentFileNotFoundException.class, () -> service.downloadPdf(34L));
        verify(documentStorage, never()).read(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void mapsMissingStorageObjectToFileNotFound() {
        givenDocumentFound();
        when(documentStorage.read("documents/34.pdf"))
                .thenThrow(new DocumentObjectNotFoundException("documents/34.pdf", new java.io.IOException("missing")));
        assertThrows(DocumentFileNotFoundException.class, () -> service.downloadPdf(34L));
    }

    @Test
    void mapsNullAndEmptyStorageContentToFileNotFound() {
        givenDocumentFound();
        when(documentStorage.read("documents/34.pdf")).thenReturn(null);
        assertThrows(DocumentFileNotFoundException.class, () -> service.downloadPdf(34L));
        when(documentStorage.read("documents/34.pdf")).thenReturn(new byte[0]);
        assertThrows(DocumentFileNotFoundException.class, () -> service.downloadPdf(34L));
    }

    @Test
    void propagatesUnexpectedStorageFailures() {
        givenDocumentFound();
        DocumentStorageException failure = new DocumentStorageException("storage unavailable", new java.io.IOException());
        when(documentStorage.read("documents/34.pdf")).thenThrow(failure);

        assertSame(failure, assertThrows(DocumentStorageException.class, () -> service.downloadPdf(34L)));
    }

    private void givenDocumentFound() {
        when(documentRepository.findWithTemplateById(34L)).thenReturn(Optional.of(document));
    }
}
