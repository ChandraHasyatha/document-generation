package com.growfin.document_generation.controller;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;
import com.growfin.document_generation.dto.DocumentDetailsResponse;
import com.growfin.document_generation.dto.DocumentHistoryResponse;
import com.growfin.document_generation.dto.DocumentPdfDownload;
import com.growfin.document_generation.dto.DocumentTemplateSnapshot;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.service.DocumentCreationService;
import com.growfin.document_generation.service.DocumentHistoryService;
import com.growfin.document_generation.service.DocumentReadService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentCreationService documentCreationService;
    private final DocumentHistoryService documentHistoryService;
    private final DocumentReadService documentReadService;

    public DocumentController(
            DocumentCreationService documentCreationService,
            DocumentHistoryService documentHistoryService,
            DocumentReadService documentReadService) {
        this.documentCreationService = documentCreationService;
        this.documentHistoryService = documentHistoryService;
        this.documentReadService = documentReadService;
    }

    @PostMapping
    public ResponseEntity<DocumentCreationResponse> createDocument(
            @Valid @RequestBody CreateDocumentRequest request) {
        return ResponseEntity.accepted().body(documentCreationService.createDocument(request));
    }

    @GetMapping
    public ResponseEntity<DocumentHistoryResponse> getDocuments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) DocumentStatus status,
            @RequestParam(required = false) Long templateId,
            @RequestParam(required = false) LocalDate startDate,
            @RequestParam(required = false) LocalDate endDate) {
        return ResponseEntity.ok(documentHistoryService.findHistory(page, size, status, templateId, startDate, endDate));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DocumentDetailsResponse> getDocumentDetails(@PathVariable Long id) {
        return ResponseEntity.ok(documentReadService.getDetails(id));
    }

    @GetMapping("/{id}/template-version")
    public ResponseEntity<DocumentTemplateSnapshot> getDocumentTemplateSnapshot(@PathVariable Long id) {
        return ResponseEntity.ok(documentReadService.getTemplateSnapshot(id));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadDocumentPdf(@PathVariable Long id) {
        DocumentPdfDownload pdf = documentReadService.downloadPdf(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(pdf.content().length)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(pdf.filename(), StandardCharsets.UTF_8).build().toString())
                .body(pdf.content());
    }
}
