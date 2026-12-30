package com.growfin.document_generation.entity;

/** Lifecycle state of a generated document. */
public enum DocumentStatus {
    QUEUED,
    RENDERING,
    READY,
    FAILED
}
