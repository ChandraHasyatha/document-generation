package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.TemplateRequest;
import com.growfin.document_generation.dto.TemplateResponse;
import java.util.List;

public interface TemplateService {
    TemplateResponse createTemplate(TemplateRequest request);

    List<TemplateResponse> getAllTemplates();

    TemplateResponse getTemplateById(Long id);

    TemplateResponse updateTemplate(Long id, TemplateRequest request);

    void deleteTemplate(Long id);
}
