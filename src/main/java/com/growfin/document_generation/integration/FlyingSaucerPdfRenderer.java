package com.growfin.document_generation.integration;

import com.growfin.document_generation.exception.PdfRenderingException;
import com.growfin.document_generation.service.PdfRenderer;
import java.io.ByteArrayOutputStream;
import org.springframework.stereotype.Component;
import org.xhtmlrenderer.pdf.ITextRenderer;

/** PDF adapter backed by Flying Saucer and OpenPDF. */
@Component
public class FlyingSaucerPdfRenderer implements PdfRenderer {

    @Override
    public byte[] renderToPdf(String renderedHtml) {
        if (renderedHtml == null || renderedHtml.isBlank()) {
            throw new PdfRenderingException("Rendered HTML must not be empty");
        }
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ITextRenderer renderer = new ITextRenderer();
            renderer.setDocumentFromString(renderedHtml);
            renderer.layout();
            renderer.createPDF(output);
            return output.toByteArray();
        } catch (Exception exception) {
            throw new PdfRenderingException("Could not convert rendered HTML to PDF", exception);
        }
    }
}
