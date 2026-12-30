package com.growfin.document_generation.dto;

/** PDF bytes and download filename returned by the document read service. */
public record DocumentPdfDownload(byte[] content, String filename) {
}
