package com.growfin.document_generation.repository;

import com.growfin.document_generation.entity.DocTemplateVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Read and append-only persistence operations for template versions. */
public interface DocTemplateVersionRepository extends JpaRepository<DocTemplateVersion, Long> {

    Optional<DocTemplateVersion> findByTemplateIdAndVersionNumber(Long templateId, Integer versionNumber);

    Optional<DocTemplateVersion> findTopByTemplateIdOrderByVersionNumberDesc(Long templateId);

    List<DocTemplateVersion> findAllByTemplateIdOrderByVersionNumberDesc(Long templateId);
}
