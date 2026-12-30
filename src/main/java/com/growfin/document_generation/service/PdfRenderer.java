package com.growfin.document_generation.service;

/** Converts already-rendered HTML into PDF bytes. */
public interface PdfRenderer {
    byte[] renderToPdf(String renderedHtml);
}
