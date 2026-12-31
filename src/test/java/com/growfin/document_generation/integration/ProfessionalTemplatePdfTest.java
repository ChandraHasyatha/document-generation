package com.growfin.document_generation.integration;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.service.InvoiceDataCalculator;
import com.growfin.document_generation.service.MustacheTemplateRenderer;
import com.growfin.document_generation.service.TemplateValidationService;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class ProfessionalTemplatePdfTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final InvoiceDataCalculator calculator = new InvoiceDataCalculator(objectMapper);
    private final TemplateValidationService validation = new TemplateValidationService(objectMapper, calculator);
    private final MustacheTemplateRenderer renderer = new MustacheTemplateRenderer(objectMapper);
    private final FlyingSaucerPdfRenderer pdfRenderer = new FlyingSaucerPdfRenderer();

    @Test
    void validatesRendersAndCreatesInvoicePdfWithDerivedTotal() {
        String html = "<html><body><h1>Invoice {{invoiceNumber}}</h1><table>{{#items}}<tr><td>{{name}}</td>"
                + "<td>{{lineTotal}}</td></tr>{{/items}}</table><p>Total {{grandTotal}}</p></body></html>";
        String data = "{\"invoiceNumber\":\"NS-42\",\"items\":[{\"name\":\"Design\","
                + "\"quantity\":2,\"unitPrice\":125}],\"taxRate\":8}";

        String prepared = validation.validateAndPrepare(html, data, TemplateType.INVOICE);
        byte[] pdf = pdfRenderer.renderToPdf(renderer.render(html, "", prepared));

        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
    }

    @Test
    void validatesRendersAndCreatesCertificatePdf() {
        String html = "<html><body><h1>{{certificateTitle}}</h1><p>{{recipient.name}}</p>"
                + "<p>{{achievement.name}}</p><p>{{authorizedPerson.name}}</p></body></html>";
        String data = "{\"certificateTitle\":\"Certificate of Achievement\","
                + "\"recipient\":{\"name\":\"Jordan Rivera\"},"
                + "\"achievement\":{\"name\":\"Advanced Product Design\"},"
                + "\"authorizedPerson\":{\"name\":\"Morgan Ellis\"}}";

        validation.validate(html, data);
        byte[] pdf = pdfRenderer.renderToPdf(renderer.render(html, "", data));

        assertTrue(new String(pdf, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
    }
}
