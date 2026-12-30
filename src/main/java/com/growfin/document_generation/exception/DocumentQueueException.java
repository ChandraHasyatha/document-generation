package com.growfin.document_generation.exception;

/** Indicates that a persisted document could not be queued for processing. */
public class DocumentQueueException extends RuntimeException {

    private final Long documentId;
    private final boolean statusUpdateFailed;

    public DocumentQueueException(Long documentId, Throwable cause, boolean statusUpdateFailed) {
        super(statusUpdateFailed
                ? "Document " + documentId + " could not be queued and its failure status could not be saved; inspect its persisted status"
                : "Document " + documentId + " could not be queued and was marked FAILED", cause);
        this.documentId = documentId;
        this.statusUpdateFailed = statusUpdateFailed;
    }

    public Long getDocumentId() {
        return documentId;
    }

    public boolean isStatusUpdateFailed() {
        return statusUpdateFailed;
    }
}
