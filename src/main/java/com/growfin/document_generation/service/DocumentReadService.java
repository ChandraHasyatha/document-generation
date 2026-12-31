package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.DocumentDetailsResponse;
import com.growfin.document_generation.dto.DocumentPdfDownload;
import com.growfin.document_generation.dto.DocumentTemplateSnapshot;

/** Reads document metadata and generated PDF output. */
public interface DocumentReadService {

    DocumentDetailsResponse getDetails(Long documentId);

    DocumentPdfDownload downloadPdf(Long documentId);

    DocumentTemplateSnapshot getTemplateSnapshot(Long documentId);
}
