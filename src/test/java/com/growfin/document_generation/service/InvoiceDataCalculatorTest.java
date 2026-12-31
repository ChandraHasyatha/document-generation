package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.exception.InvalidTemplateDataException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class InvoiceDataCalculatorTest {

    private InvoiceDataCalculator calculator;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        calculator = new InvoiceDataCalculator(objectMapper);
    }

    @Test
    void derivesAccurateLineTotalsTaxAndGrandTotal() throws Exception {
        String prepared = calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"name\":\"Design\",\"quantity\":2,\"unitPrice\":19.99},"
                        + "{\"name\":\"Review\",\"quantity\":1,\"unitPrice\":10}],\"taxRate\":8.25}");
        var result = objectMapper.readTree(prepared);

        assertEquals("39.98", result.get("items").get(0).get("lineTotal").asString());
        assertEquals("10.00", result.get("items").get(1).get("lineTotal").asString());
        assertEquals("49.98", result.get("subtotal").asString());
        assertEquals("4.12", result.get("taxAmount").asString());
        assertEquals("54.10", result.get("grandTotal").asString());
    }

    @Test
    void rejectsInvalidQuantitiesAndTaxRates() {
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"quantity\":0,\"unitPrice\":10}]}"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"quantity\":1,\"unitPrice\":10}],\"taxRate\":101}"));
    }

    @Test
    void replacesAnyCallerSuppliedTotalsWithDerivedAmounts() throws Exception {
        String prepared = calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"quantity\":2,\"unitPrice\":10,\"lineTotal\":999}],"
                        + "\"subtotal\":999,\"taxRate\":10,\"taxAmount\":999,\"grandTotal\":999}");
        var result = objectMapper.readTree(prepared);

        assertEquals("20.00", result.get("items").get(0).get("lineTotal").asString());
        assertEquals("20.00", result.get("subtotal").asString());
        assertEquals("2.00", result.get("taxAmount").asString());
        assertEquals("22.00", result.get("grandTotal").asString());
    }

    @Test
    void leavesNonInvoiceJsonUnchanged() {
        String input = "{\"recipient\":{\"name\":\"Jordan\"}}";
        assertEquals(input, calculator.prepare(TemplateType.CERTIFICATE, input));
    }

    @Test
    void validatesInvoiceStructureAndEveryNumericBoundary() {
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE, "null"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE, "not-json"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE, "{\"items\":[]}"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE, "{\"items\":[1]}"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"unitPrice\":10}]}"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"quantity\":\"one\",\"unitPrice\":10}]}"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"quantity\":1,\"unitPrice\":-0.01}]}"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"quantity\":1,\"unitPrice\":10}],\"taxRate\":\"bad\"}"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepare(TemplateType.INVOICE,
                "{\"items\":[{\"quantity\":1,\"unitPrice\":10}],\"taxRate\":-0.1}"));
        assertThrows(InvalidTemplateDataException.class, () -> calculator.prepareDraft("{\"items\":[]}"));
    }

    @Test
    void draftPreparationOnlyCalculatesInvoiceShapedData() {
        String data = "{\"recipient\":{\"name\":\"Rae\"}}";
        assertEquals(data, calculator.prepareDraft(data));
        assertEquals(data, calculator.prepare(null, data));
    }

    @Test
    void acceptsZeroPriceAndMaximumTaxRateWithStringNumbers() throws Exception {
        String prepared = calculator.prepareDraft(
                "{\"items\":[{\"quantity\":\"1.5\",\"unitPrice\":\"0\"}],\"taxRate\":100}");
        var result = objectMapper.readTree(prepared);
        assertEquals("0.00", result.get("subtotal").asString());
        assertEquals("0.00", result.get("taxAmount").asString());
        assertEquals("0.00", result.get("grandTotal").asString());
    }

    @Test
    void defaultsTaxRateToZeroWhenOmitted() throws Exception {
        var result = objectMapper.readTree(calculator.prepareDraft(
                "{\"items\":[{\"quantity\":1,\"unitPrice\":12.50}]}"));
        assertEquals("12.50", result.get("subtotal").asString());
        assertEquals("0.00", result.get("taxAmount").asString());
        assertEquals("12.50", result.get("grandTotal").asString());
    }

    @Test
    void reportsSerializerFailureWhenPreparedInvoiceCannotBeSerialized() throws Exception {
        ObjectMapper failingMapper = mock(ObjectMapper.class);
        JsonNode invoice = objectMapper.readTree("{\"items\":[{\"quantity\":1,\"unitPrice\":2}]}");
        when(failingMapper.readTree(anyString())).thenReturn(invoice);
        JacksonException serializationFailure = mock(JacksonException.class);
        doThrow(serializationFailure).when(failingMapper).writeValueAsString(any(JsonNode.class));

        InvalidTemplateDataException failure = assertThrows(InvalidTemplateDataException.class,
                () -> new InvoiceDataCalculator(failingMapper).prepareDraft("{\"items\":[]}"));

        assertEquals("Invoice data could not be prepared", failure.getMessage());
        assertEquals(serializationFailure, failure.getCause());
    }
}
