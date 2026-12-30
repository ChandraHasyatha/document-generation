package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.CreateDocumentRequest;
import com.growfin.document_generation.dto.DocumentCreationResponse;

/** Coordinates persistence and queuing of a document generation request. */
public interface DocumentCreationService {

    DocumentCreationResponse createDocument(CreateDocumentRequest request);
}
