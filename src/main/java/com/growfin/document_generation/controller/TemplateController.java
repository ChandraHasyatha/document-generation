package com.growfin.document_generation.controller;

import com.growfin.document_generation.dto.TemplateRequest;
import com.growfin.document_generation.dto.TemplateResponse;
import com.growfin.document_generation.dto.DraftTemplatePreviewRequest;
import com.growfin.document_generation.service.DocumentGenerationService;
import com.growfin.document_generation.service.TemplateService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/templates")
public class TemplateController {

    private final TemplateService templateService;
    private final DocumentGenerationService documentGenerationService;

    public TemplateController(TemplateService templateService, DocumentGenerationService documentGenerationService) {
        this.templateService = templateService;
        this.documentGenerationService = documentGenerationService;
    }

    @PostMapping
    public ResponseEntity<TemplateResponse> createTemplate(@Valid @RequestBody TemplateRequest request) {
        TemplateResponse created = templateService.createTemplate(request);
        return ResponseEntity.created(URI.create("/api/templates/" + created.id())).body(created);
    }

    @GetMapping
    public ResponseEntity<List<TemplateResponse>> getAllTemplates() {
        return ResponseEntity.ok(templateService.getAllTemplates());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TemplateResponse> getTemplateById(@PathVariable Long id) {
        return ResponseEntity.ok(templateService.getTemplateById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TemplateResponse> updateTemplate(
            @PathVariable Long id, @Valid @RequestBody TemplateRequest request) {
        return ResponseEntity.ok(templateService.updateTemplate(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTemplate(@PathVariable Long id) {
        templateService.deleteTemplate(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/{id:\\d+}/pdf", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> generatePdf(@PathVariable Long id, @RequestBody JsonNode data) {
        byte[] pdf = documentGenerationService.generatePdf(id, data.toString());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"template-" + id + ".pdf\"")
                .body(pdf);
    }

    @PostMapping(value = "/preview/pdf", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> previewDraft(@Valid @RequestBody DraftTemplatePreviewRequest request) {
        byte[] pdf = documentGenerationService.generateDraftPdf(
                request.html(), request.css(), request.data().toString());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"draft-preview.pdf\"")
                .body(pdf);
    }
}
