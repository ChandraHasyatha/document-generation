package com.growfin.document_generation.service;

public interface DocumentGenerationService {
    byte[] generatePdf(Long templateId, String jsonData);

    byte[] generateDraftPdf(String html, String css, String jsonData);
}
