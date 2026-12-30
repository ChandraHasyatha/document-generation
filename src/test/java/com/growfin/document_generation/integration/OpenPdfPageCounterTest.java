package com.growfin.document_generation.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class OpenPdfPageCounterTest {

    @Test
    void readsPageCountFromGeneratedPdfBytes() {
        byte[] pdf = new FlyingSaucerPdfRenderer().renderToPdf(
                "<html><head><style>@page { size: A4; margin: 24pt; }</style></head>"
                        + "<body><h1>Generated invoice</h1></body></html>");

        assertEquals(1, new OpenPdfPageCounter().countPages(pdf));
    }
}
