package com.growfin.document_generation.repository;

import com.growfin.document_generation.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence operations for document generation records. */
public interface DocumentRepository extends JpaRepository<Document, Long> {
}
