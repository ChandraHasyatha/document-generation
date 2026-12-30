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

    public DocumentGenerationServiceImpl(
            DocTemplateRepository templateRepository,
            TemplateRenderer templateRenderer,
            PdfRenderer pdfRenderer) {
        this.templateRepository = templateRepository;
        this.templateRenderer = templateRenderer;
        this.pdfRenderer = pdfRenderer;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generatePdf(Long templateId, String jsonData) {
        DocTemplate template = templateRepository.findById(templateId)
                .orElseThrow(() -> new TemplateNotFoundException(templateId));
        String renderedHtml = templateRenderer.render(template.getHtml(), template.getCss(), jsonData);
        return pdfRenderer.renderToPdf(renderedHtml);
    }
}
