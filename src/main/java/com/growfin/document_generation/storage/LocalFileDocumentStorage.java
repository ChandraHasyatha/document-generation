package com.growfin.document_generation.storage;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Local filesystem adapter; an S3-compatible adapter can implement the same contract later. */
@Component
public class LocalFileDocumentStorage implements DocumentStorage {

    private final Path storageRoot;

    public LocalFileDocumentStorage(
            @Value("${document.storage.local.directory:./storage}") String storageDirectory) {
        this.storageRoot = Path.of(storageDirectory).toAbsolutePath().normalize();
    }

    @Override
    public String store(Long documentId, byte[] pdfBytes) {
        if (documentId == null || documentId <= 0) {
            throw new IllegalArgumentException("documentId must be a positive value");
        }
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException("PDF content must not be empty");
        }

        String fileKey = "documents/" + documentId + ".pdf";
        Path target = storageRoot.resolve(fileKey).normalize();
        if (!target.startsWith(storageRoot)) {
            throw new IllegalArgumentException("Invalid document storage key");
        }
        Path temporary = target.resolveSibling(target.getFileName() + "." + UUID.randomUUID() + ".tmp");

        try {
            Files.createDirectories(target.getParent());
            Files.write(temporary, pdfBytes);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return fileKey;
        } catch (IOException exception) {
            throw new DocumentStorageException("Could not store PDF for document " + documentId, exception);
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
                // Best effort cleanup; storage failure is reported by the write/move operation above.
            }
        }
    }
}
