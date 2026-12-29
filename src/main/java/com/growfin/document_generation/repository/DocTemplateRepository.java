package com.growfin.document_generation.repository;

import com.growfin.document_generation.entity.DocTemplate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence operations for document templates. */
public interface DocTemplateRepository extends JpaRepository<DocTemplate, Long> {

    Optional<DocTemplate> findByName(String name);

    boolean existsByName(String name);
}
