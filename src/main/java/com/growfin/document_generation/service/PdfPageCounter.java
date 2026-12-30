package com.growfin.document_generation.service;

/** Reads the page count from generated PDF bytes. */
public interface PdfPageCounter {

    int countPages(byte[] pdfBytes);
}
