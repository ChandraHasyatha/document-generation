package com.growfin.document_generation.service;

import com.growfin.document_generation.entity.DocTemplate;
import com.growfin.document_generation.entity.DocTemplateVersion;
import com.growfin.document_generation.repository.DocTemplateRepository;
import com.growfin.document_generation.repository.DocTemplateVersionRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Owns creation and lookup of immutable template versions. */
@Service
@Transactional
public class TemplateVersionService {

    private final DocTemplateVersionRepository versionRepository;
    private final DocTemplateRepository templateRepository;

    public TemplateVersionService(
            DocTemplateVersionRepository versionRepository,
            DocTemplateRepository templateRepository) {
        this.versionRepository = versionRepository;
        this.templateRepository = templateRepository;
    }

    public DocTemplateVersion createNextVersion(DocTemplate template) {
        int current = template.getCurrentVersionNumber() == null ? 0 : template.getCurrentVersionNumber();
        int latest = versionRepository.findTopByTemplateIdOrderByVersionNumberDesc(template.getId())
                .map(DocTemplateVersion::getVersionNumber)
                .orElse(0);
        int nextVersion = Math.max(current, latest) + 1;

        DocTemplateVersion version = versionRepository.saveAndFlush(new DocTemplateVersion(
                template,
                nextVersion,
                template.getName(),
                template.getType(),
                template.getHtml(),
                template.getCss(),
                template.getSampleData()));
        template.setCurrentVersionNumber(nextVersion);
        templateRepository.saveAndFlush(template);
        return version;
    }

    public DocTemplateVersion getCurrentVersion(DocTemplate template) {
        Integer current = template.getCurrentVersionNumber();
        if (current != null && current > 0) {
            return versionRepository.findByTemplateIdAndVersionNumber(template.getId(), current)
                    .orElseThrow(() -> new IllegalStateException(
                            "Current template version " + current + " is missing for template " + template.getId()));
        }

        Optional<DocTemplateVersion> latest = versionRepository.findTopByTemplateIdOrderByVersionNumberDesc(template.getId());
        if (latest.isPresent()) {
            template.setCurrentVersionNumber(latest.get().getVersionNumber());
            templateRepository.saveAndFlush(template);
            return latest.get();
        }
        return createNextVersion(template);
    }
}
