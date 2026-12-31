package com.growfin.document_generation.repository;

import com.growfin.document_generation.entity.Document;
import com.growfin.document_generation.entity.DocumentStatus;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** Persistence operations for document generation records. */
public interface DocumentRepository extends JpaRepository<Document, Long> {

    /** Returns document history with optional status, template, and inclusive date filters. */
    @Query(value = """
            select document from Document document
             where (:status is null or document.status = :status)
               and (:templateId is null or document.template.id = :templateId)
               and (:startDateTime is null or document.createdAt >= :startDateTime)
               and (:endDateExclusive is null or document.createdAt < :endDateExclusive)
            """,
            countQuery = """
            select count(document) from Document document
             where (:status is null or document.status = :status)
               and (:templateId is null or document.template.id = :templateId)
               and (:startDateTime is null or document.createdAt >= :startDateTime)
               and (:endDateExclusive is null or document.createdAt < :endDateExclusive)
            """)
    Page<Document> findHistory(
            @Param("status") DocumentStatus status,
            @Param("templateId") Long templateId,
            @Param("startDateTime") LocalDateTime startDateTime,
            @Param("endDateExclusive") LocalDateTime endDateExclusive,
            Pageable pageable);

    @EntityGraph(attributePaths = "template")
    Optional<Document> findWithTemplateById(Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update Document document
               set document.status = :rendering,
                   document.lastError = null,
                   document.finishedAt = null
             where document.id = :id
               and document.status in (:queued, :failed)
            """)
    int claimForRendering(
            @Param("id") Long id,
            @Param("queued") DocumentStatus queued,
            @Param("failed") DocumentStatus failed,
            @Param("rendering") DocumentStatus rendering);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update Document document
               set document.status = :ready,
                   document.fileKey = :fileKey,
                   document.sizeBytes = :sizeBytes,
                   document.pages = :pages,
                   document.lastError = null,
                   document.finishedAt = :finishedAt
             where document.id = :id and document.status = :rendering
            """)
    int markReady(
            @Param("id") Long id,
            @Param("fileKey") String fileKey,
            @Param("sizeBytes") Long sizeBytes,
            @Param("pages") Integer pages,
            @Param("finishedAt") LocalDateTime finishedAt,
            @Param("rendering") DocumentStatus rendering,
            @Param("ready") DocumentStatus ready);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update Document document
               set document.status = :failed,
                   document.lastError = :lastError,
                   document.finishedAt = :finishedAt
             where document.id = :id and document.status = :rendering
            """)
    int markFailed(
            @Param("id") Long id,
            @Param("lastError") String lastError,
            @Param("finishedAt") LocalDateTime finishedAt,
            @Param("rendering") DocumentStatus rendering,
            @Param("failed") DocumentStatus failed);

    /** Records a failure before rendering was claimed, without overwriting an active worker's state. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            update Document document
               set document.status = :failed,
                   document.lastError = :lastError,
                   document.finishedAt = :finishedAt
             where document.id = :id and document.status in (:queued, :failed)
            """)
    int markClaimFailed(
            @Param("id") Long id,
            @Param("lastError") String lastError,
            @Param("finishedAt") LocalDateTime finishedAt,
            @Param("queued") DocumentStatus queued,
            @Param("failed") DocumentStatus failed);
}
