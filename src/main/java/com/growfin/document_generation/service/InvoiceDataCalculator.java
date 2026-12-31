package com.growfin.document_generation.service;

import com.growfin.document_generation.entity.TemplateType;
import com.growfin.document_generation.exception.InvalidTemplateDataException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Derives invoice line totals, subtotal, tax, and grand total from validated input amounts. */
@Component
public class InvoiceDataCalculator {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final ObjectMapper objectMapper;

    public InvoiceDataCalculator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /** Prepares invoice JSON; non-invoice templates and invoice data without line items pass through. */
    public String prepare(TemplateType type, String jsonData) {
        if (type != TemplateType.INVOICE) {
            return jsonData;
        }
        return prepareInvoice(jsonData);
    }

    /** Draft preview has no persisted template type, so invoice-shaped data is detected by its items field. */
    public String prepareDraft(String jsonData) {
        JsonNode root = readObject(jsonData);
        return root.has("items") ? calculate((ObjectNode) root) : jsonData;
    }

    private String prepareInvoice(String jsonData) {
        JsonNode root = readObject(jsonData);
        return root.has("items") ? calculate((ObjectNode) root) : jsonData;
    }

    private JsonNode readObject(String jsonData) {
        try {
            JsonNode root = objectMapper.readTree(jsonData);
            if (root == null || !root.isObject()) {
                throw new InvalidTemplateDataException("Invoice data must be a JSON object");
            }
            return root;
        } catch (JacksonException exception) {
            throw new InvalidTemplateDataException("Invoice data contains malformed JSON", exception);
        }
    }

    private String calculate(ObjectNode invoice) {
        JsonNode itemsNode = invoice.get("items");
        if (!(itemsNode instanceof ArrayNode items) || items.isEmpty()) {
            throw new InvalidTemplateDataException("Invoice items must be a non-empty JSON array");
        }

        BigDecimal subtotal = ZERO;
        int lineNumber = 0;
        for (JsonNode itemNode : items) {
            lineNumber++;
            if (!(itemNode instanceof ObjectNode item)) {
                throw new InvalidTemplateDataException("Invoice item " + lineNumber + " must be a JSON object");
            }
            BigDecimal quantity = decimal(item.get("quantity"), "items[" + (lineNumber - 1) + "].quantity");
            BigDecimal unitPrice = decimal(item.get("unitPrice"), "items[" + (lineNumber - 1) + "].unitPrice");
            if (quantity.signum() <= 0) {
                throw new InvalidTemplateDataException("Invoice item " + lineNumber + " quantity must be greater than zero");
            }
            if (unitPrice.signum() < 0) {
                throw new InvalidTemplateDataException("Invoice item " + lineNumber + " unitPrice cannot be negative");
            }
            BigDecimal lineTotal = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
            item.put("lineTotal", lineTotal.toPlainString());
            subtotal = subtotal.add(lineTotal);
        }

        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxRate = invoice.has("taxRate")
                ? decimal(invoice.get("taxRate"), "taxRate")
                : BigDecimal.ZERO;
        if (taxRate.signum() < 0 || taxRate.compareTo(ONE_HUNDRED) > 0) {
            throw new InvalidTemplateDataException("Invoice taxRate must be between 0 and 100");
        }
        BigDecimal taxAmount = subtotal.multiply(taxRate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        invoice.put("subtotal", subtotal.toPlainString());
        invoice.put("taxAmount", taxAmount.toPlainString());
        invoice.put("grandTotal", subtotal.add(taxAmount).setScale(2, RoundingMode.HALF_UP).toPlainString());
        try {
            return objectMapper.writeValueAsString(invoice);
        } catch (JacksonException exception) {
            throw new InvalidTemplateDataException("Invoice data could not be prepared", exception);
        }
    }

    private BigDecimal decimal(JsonNode value, String field) {
        if (value == null || value.isNull() || (!value.isNumber() && !value.isTextual())) {
            throw new InvalidTemplateDataException("Invoice field " + field + " must be a number");
        }
        try {
            return new BigDecimal(value.asString());
        } catch (NumberFormatException exception) {
            throw new InvalidTemplateDataException("Invoice field " + field + " must be a valid number", exception);
        }
    }
}
