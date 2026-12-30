package com.growfin.document_generation.controller;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;
import com.growfin.document_generation.dto.DocumentHistoryResponse;
import com.growfin.document_generation.entity.DocumentStatus;
import com.growfin.document_generation.service.DocumentCreationService;
import com.growfin.document_generation.service.DocumentHistoryService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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

    public DocumentController(
            DocumentCreationService documentCreationService,
            DocumentHistoryService documentHistoryService) {
        this.documentCreationService = documentCreationService;
        this.documentHistoryService = documentHistoryService;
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
            @RequestParam(required = false) Long templateId) {
        return ResponseEntity.ok(documentHistoryService.findHistory(page, size, status, templateId));
    }
}
