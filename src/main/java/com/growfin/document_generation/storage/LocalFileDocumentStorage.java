package com.growfin.document_generation.storage;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.NoSuchFileException;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Explicit local filesystem storage adapter. */
@Component
@Profile("local-storage")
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

    @Override
    public byte[] read(String fileKey) {
        Path file = resolveKey(fileKey);
        try {
            return Files.readAllBytes(file);
        } catch (NoSuchFileException exception) {
            throw new DocumentObjectNotFoundException(fileKey, exception);
        } catch (IOException exception) {
            throw new DocumentStorageException("Could not read document object " + fileKey, exception);
        }
    }

    @Override
    public void delete(String fileKey) {
        Path file = resolveKey(fileKey);
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            throw new DocumentStorageException("Could not delete document object " + fileKey, exception);
        }
    }

    private Path resolveKey(String fileKey) {
        if (fileKey == null || fileKey.isBlank()) {
            throw new IllegalArgumentException("fileKey must not be blank");
        }
        Path file = storageRoot.resolve(fileKey).normalize();
        if (!file.startsWith(storageRoot)) {
            throw new IllegalArgumentException("Invalid document storage key");
        }
        return file;
    }
}
