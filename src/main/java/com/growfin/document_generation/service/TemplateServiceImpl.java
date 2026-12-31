package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.TemplateRequest;
import com.growfin.document_generation.dto.TemplateResponse;
import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.exception.DuplicateTemplateNameException;
import com.growfin.document_generation.exception.TemplateNotFoundException;
import com.growfin.document_generation.repository.DocTemplateRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TemplateServiceImpl implements TemplateService {

    private final DocTemplateRepository templateRepository;
    private final TemplateVersionService templateVersionService;
    private final TemplateValidationService templateValidationService;

    public TemplateServiceImpl(
            DocTemplateRepository templateRepository,
            TemplateVersionService templateVersionService,
            TemplateValidationService templateValidationService) {
        this.templateRepository = templateRepository;
        this.templateVersionService = templateVersionService;
        this.templateValidationService = templateValidationService;
    }

    @Override
    public TemplateResponse createTemplate(TemplateRequest request) {
        if (templateRepository.existsByName(request.name())) {
            throw new DuplicateTemplateNameException(request.name());
        }
        templateValidationService.validateAndPrepare(request.html(), request.sampleData(), request.type());

        DocTemplate template = new DocTemplate(
                request.name(), request.type(), request.html(), request.css(), request.sampleData());
        DocTemplate created = templateRepository.saveAndFlush(template);
        templateVersionService.createNextVersion(created);
        return TemplateResponse.from(created);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TemplateResponse> getAllTemplates() {
        return templateRepository.findAll().stream().map(TemplateResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TemplateResponse getTemplateById(Long id) {
        return TemplateResponse.from(findTemplate(id));
    }

    @Override
    public TemplateResponse updateTemplate(Long id, TemplateRequest request) {
        DocTemplate template = findTemplate(id);
        if (!template.getName().equals(request.name()) && templateRepository.existsByName(request.name())) {
            throw new DuplicateTemplateNameException(request.name());
        }
        templateValidationService.validateAndPrepare(request.html(), request.sampleData(), request.type());

        template.setName(request.name());
        template.setType(request.type());
        template.setHtml(request.html());
        template.setCss(request.css());
        template.setSampleData(request.sampleData());
        templateVersionService.createNextVersion(template);
        return TemplateResponse.from(template);
    }

    @Override
    public void deleteTemplate(Long id) {
        templateRepository.delete(findTemplate(id));
    }

    private DocTemplate findTemplate(Long id) {
        return templateRepository.findById(id).orElseThrow(() -> new TemplateNotFoundException(id));
    }

}
