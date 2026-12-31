package com.growfin.document_generation.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class OpenPdfPageCounterTest {

    @Test
    void readsPageCountFromGeneratedPdfBytes() {
        byte[] pdf = new FlyingSaucerPdfRenderer().renderToPdf(
                "<html><head><style>@page { size: A4; margin: 24pt; }</style></head>"
                        + "<body><h1>Generated invoice</h1></body></html>");

        assertEquals(1, new OpenPdfPageCounter().countPages(pdf));
    }

    @Test
    void rejectsEmptyAndMalformedPdfBytes() {
        OpenPdfPageCounter counter = new OpenPdfPageCounter();
        assertThrows(IllegalArgumentException.class, () -> counter.countPages(null));
        assertThrows(IllegalArgumentException.class, () -> counter.countPages(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> counter.countPages("not a PDF".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
}
