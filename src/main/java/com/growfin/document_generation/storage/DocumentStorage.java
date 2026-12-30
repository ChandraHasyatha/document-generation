package com.growfin.document_generation.storage;

/** Stores generated PDF content and returns a stable storage key. */
public interface DocumentStorage {

    String store(Long documentId, byte[] pdfBytes);

    byte[] read(String fileKey);

    void delete(String fileKey);
}
