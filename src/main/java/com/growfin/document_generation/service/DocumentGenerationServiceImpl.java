package com.growfin.document_generation.service;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.exception.TemplateNotFoundException;
import com.growfin.document_generation.repository.DocTemplateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentGenerationServiceImpl implements DocumentGenerationService {

    private final DocTemplateRepository templateRepository;
    private final TemplateRenderer templateRenderer;
    private final PdfRenderer pdfRenderer;
    private final TemplateValidationService templateValidationService;

    public DocumentGenerationServiceImpl(
            DocTemplateRepository templateRepository,
            TemplateRenderer templateRenderer,
            PdfRenderer pdfRenderer,
            TemplateValidationService templateValidationService) {
        this.templateRepository = templateRepository;
        this.templateRenderer = templateRenderer;
        this.pdfRenderer = pdfRenderer;
        this.templateValidationService = templateValidationService;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generatePdf(Long templateId, String jsonData) {
        DocTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new TemplateNotFoundException(templateId));
        String preparedData = templateValidationService.validateAndPrepare(template.getHtml(), jsonData, template.getType());
        String renderedHtml = templateRenderer.render(template.getHtml(), template.getCss(), preparedData);
        return pdfRenderer.renderToPdf(renderedHtml);
    }

    @Override
    public byte[] generateDraftPdf(String html, String css, String jsonData) {
        String preparedData = templateValidationService.validateAndPrepareDraft(html, jsonData);
        String renderedHtml = templateRenderer.render(html, css, preparedData);
        return pdfRenderer.renderToPdf(renderedHtml);
    }
}
