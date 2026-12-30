package com.growfin.document_generation.service;

public interface DocumentGenerationService {
    byte[] generatePdf(Long templateId, String jsonData);
}
