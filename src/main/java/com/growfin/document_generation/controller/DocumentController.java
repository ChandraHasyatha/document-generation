package com.growfin.document_generation.controller;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;
import com.growfin.document_generation.service.DocumentCreationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentCreationService documentCreationService;

    public DocumentController(DocumentCreationService documentCreationService) {
        this.documentCreationService = documentCreationService;
    }

    @PostMapping
    public ResponseEntity<DocumentCreationResponse> createDocument(
            @Valid @RequestBody CreateDocumentRequest request) {
        return ResponseEntity.accepted().body(documentCreationService.createDocument(request));
    }
}
