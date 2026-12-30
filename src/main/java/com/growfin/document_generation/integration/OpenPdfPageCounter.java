package com.growfin.document_generation.integration;

import com.growfin.document_generation.service.PdfPageCounter;
import java.io.IOException;
import org.openpdf.text.pdf.PdfReader;
import org.springframework.stereotype.Component;

/** Extracts page counts from PDF bytes using the OpenPDF library already used by Flying Saucer. */
@Component
public class OpenPdfPageCounter implements PdfPageCounter {

    @Override
    public int countPages(byte[] pdfBytes) {
        if (pdfBytes == null || pdfBytes.length == 0) {
            throw new IllegalArgumentException("PDF content must not be empty");
        }

        PdfReader reader = null;
        try {
            reader = new PdfReader(pdfBytes);
            return reader.getNumberOfPages();
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read generated PDF page count", exception);
        } finally {
            if (reader != null) {
                reader.close();
            }
        }
    }
}
