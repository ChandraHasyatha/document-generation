package com.growfin.document_generation.integration;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.growfin.document_generation.exception.PdfRenderingException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class FlyingSaucerPdfRendererTest {

    private final FlyingSaucerPdfRenderer renderer = new FlyingSaucerPdfRenderer();

    @Test
    void convertsWellFormedXhtmlToPdfBytes() {
        byte[] pdf = renderer.renderToPdf(
                "<html><head><title>Invoice</title></head><body><h1>Invoice 1001</h1></body></html>");

        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
    }

    @Test
    void rejectsEmptyRenderedHtml() {
        assertThrows(PdfRenderingException.class, () -> renderer.renderToPdf(" "));
    }

    @Test
    void wrapsPdfConversionFailuresWithoutLeakingRendererExceptions() {
        PdfRenderingException failure = assertThrows(PdfRenderingException.class,
                () -> renderer.renderToPdf("<html><body><p>broken</body></html>"));
        assertTrue(failure.getMessage().contains("Could not convert rendered HTML to PDF"));
    }
}
