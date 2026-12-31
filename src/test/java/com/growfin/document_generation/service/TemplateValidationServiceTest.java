package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.growfin.document_generation.exception.TemplateValidationException;
import java.io.IOException;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;
import org.xml.sax.Parser;
import org.xml.sax.SAXException;
import org.xml.sax.SAXNotRecognizedException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.XMLFilterImpl;
import tools.jackson.databind.ObjectMapper;

class TemplateValidationServiceTest {

    private TemplateValidationService validator;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        validator = new TemplateValidationService(objectMapper, new InvoiceDataCalculator(objectMapper));
    }

    @Test
    void acceptsWellFormedXhtmlAndResolvedNestedPlaceholders() {
        assertDoesNotThrow(() -> validator.validate(
                "<html><body><p>{{customer.name}}</p></body></html>",
                "{\"customer\":{\"name\":\"Ada\"}}"));
    }

    @Test
    void rejectsMalformedXhtmlWithLineAndColumn() {
        TemplateValidationException failure = assertThrows(TemplateValidationException.class,
                () -> validator.validate("<html><body><p>Invoice</body></html>", "{}"));

        assertTrue(failure.getMessage().contains("line 1"));
        assertTrue(failure.getMessage().contains("column"));
        assertTrue(failure.getErrors().containsKey("html"));
    }

    @Test
    void rejectsMissingNestedPlaceholder() {
        TemplateValidationException failure = assertThrows(TemplateValidationException.class,
                () -> validator.validate("<p>{{customer.address.city}}</p>", "{\"customer\":{}}"));

        assertTrue(failure.getMessage().contains("customer.address.city"));
    }

    @Test
    void rejectsMissingValuesInsideRepeatingSections() {
        TemplateValidationException failure = assertThrows(TemplateValidationException.class,
                () -> validator.validate(
                        "<ul>{{#items}}<li>{{name}} - {{sku}}</li>{{/items}}</ul>",
                        "{\"items\":[{\"name\":\"Pen\"}]}"));

        assertTrue(failure.getMessage().contains("sku"));
    }

    @Test
    void reportsMissingRepeatingSectionAndAllowsExplicitOptionalValues() {
        TemplateValidationException failure = assertThrows(TemplateValidationException.class,
                () -> validator.validate("<p>{{#items}}{{name}}{{/items}}</p>", "{}"));
        assertTrue(failure.getMessage().contains("items"));

        assertDoesNotThrow(() -> validator.validate(
                "<p>{{customer.name}} {{customer.nickname}}{{! optional: customer.nickname}}</p>",
                "{\"customer\":{\"name\":\"Ada\"}}"));
    }

    @Test
    void reportsMissingClosingTagAsXhtmlFailure() {
        TemplateValidationException failure = assertThrows(TemplateValidationException.class,
                () -> validator.validate("<section><p>Invoice</p>", "{}"));

        assertTrue(failure.getMessage().contains("well-formed XHTML"));
        assertTrue(failure.getErrors().get("html").contains("Malformed XHTML"));
    }

    @Test
    void calculatedInvoicePlaceholdersAreAvailableToSharedValidation() {
        assertDoesNotThrow(() -> validator.validateAndPrepare(
                "<p>Subtotal {{subtotal}}, tax {{taxAmount}}, total {{grandTotal}}</p>",
                "{\"items\":[{\"quantity\":2,\"unitPrice\":10}],\"taxRate\":10}",
                com.growfin.document_generation.entity.TemplateType.INVOICE));
    }

    @Test
    void rejectsNullBlankMalformedAndNonObjectInputs() {
        TemplateValidationException nullHtml = assertThrows(TemplateValidationException.class,
                () -> validator.validate(null, "{}"));
        assertEquals("Template HTML is required", nullHtml.getMessage());
        assertEquals("Template HTML is required", nullHtml.getErrors().get("html"));
        TemplateValidationException blankHtml = assertThrows(TemplateValidationException.class,
                () -> validator.validate("", "{}"));
        assertEquals("Template HTML is required", blankHtml.getMessage());
        assertEquals("Template HTML is required", blankHtml.getErrors().get("html"));
        assertThrows(com.growfin.document_generation.exception.InvalidTemplateDataException.class,
                () -> validator.validate("<p/>", (String) null));
        assertThrows(com.growfin.document_generation.exception.InvalidTemplateDataException.class, () -> validator.validate("<p/>", " "));
        assertThrows(com.growfin.document_generation.exception.InvalidTemplateDataException.class, () -> validator.validate("<p/>", "{broken"));
        assertThrows(com.growfin.document_generation.exception.InvalidTemplateDataException.class, () -> validator.validate("<p/>", "[]"));
        assertThrows(com.growfin.document_generation.exception.InvalidTemplateDataException.class,
                () -> validator.validate("<p/>", (java.util.Map<String, ?>) null));
        assertThrows(com.growfin.document_generation.exception.InvalidTemplateDataException.class,
                () -> validator.validate("<p/>", java.util.Map.of()));
    }

    @Test
    void validatesInvertedSectionsNestedContextsAndOptionalSection() {
        assertDoesNotThrow(() -> validator.validate(
                "<p>{{^missing}}empty{{/missing}}{{#customer}}{{name}}{{/customer}}"
                        + "{{! optional: items}}{{#items}}{{sku}}{{/items}}</p>",
                "{\"customer\":{\"name\":\"Ada\"},\"items\":[]}"));
        assertDoesNotThrow(() -> validator.validate(
                "<p>{{#enabled}}active{{/enabled}}{{#count}}number{{/count}}</p>",
                "{\"enabled\":true,\"count\":2}"));
    }

    @Test
    void exercisesDraftAndMapValidationEntryPoints() {
        String html = "<html><body>{{name}}</body></html>";
        assertDoesNotThrow(() -> validator.validateAndPrepareDraft(html, "{\"name\":\"Ada\"}"));
        assertDoesNotThrow(() -> validator.validate(html, java.util.Map.of("name", "Ada")));
        assertDoesNotThrow(() -> validator.validate(html, java.util.Map.of("name", "Ada"),
                com.growfin.document_generation.entity.TemplateType.CERTIFICATE));
        assertThrows(com.growfin.document_generation.exception.InvalidTemplateDataException.class,
                () -> validator.validateAndPrepareDraft(html, "{broken"));
        assertThrows(TemplateValidationException.class, () -> validator.validate("", "{}"));
    }

    @Test
    void handlesNumericBooleanAndObjectMustacheSectionTruthiness() {
        assertDoesNotThrow(() -> validator.validate(
                "<p>{{#count}}number{{/count}}{{#enabled}}yes{{/enabled}}"
                        + "{{^disabled}}not disabled{{/disabled}}{{#customer}}{{name}}{{/customer}}</p>",
                "{\"count\":1,\"enabled\":true,\"disabled\":false,\"customer\":{\"name\":\"Ada\"}}"));
    }

    @Test
    void validatesRepeatedNestedSectionsAndCollectsUniqueMissingPlaceholders() {
        assertDoesNotThrow(() -> validator.validate(
                "<ul>{{#groups}}{{#members}}<li>{{name}}</li>{{/members}}{{/groups}}</ul>",
                "{\"groups\":[{\"members\":[{\"name\":\"Ada\"}]}]}"));
        TemplateValidationException missing = assertThrows(TemplateValidationException.class,
                () -> validator.validate("<p>{{name}} {{name}}</p>", "{}"));
        assertEquals(1, missing.getErrors().size());
        assertEquals("Required value is missing: name", missing.getErrors().get("placeholders.name"));
    }

    @Test
    void validatesSameNameNestedSectionsCurrentContextDotAndFalseyValues() {
        assertDoesNotThrow(() -> validator.validate(
                "<p>{{#items}}{{#items}}{{.}}{{/items}}{{/items}}"
                        + "{{^emptyText}}empty{{/emptyText}}{{^zero}}zero{{/zero}}"
                        + "{{#scalar}}{{nested}}{{/scalar}}</p>",
                "{\"items\":[{\"items\":[\"inner\"]}],\"emptyText\":\"\",\"zero\":0,\"scalar\":{\"nested\":\"ok\"}}"));
        TemplateValidationException unclosed = assertThrows(TemplateValidationException.class,
                () -> validator.validate("<p>{{#items}}{{name}}</p>", "{}"));
        assertTrue(unclosed.getMessage().contains("unclosed section"));
    }

    @Test
    void handlesNonEmptyStringObjectsAndEmptyMustacheTags() {
        assertDoesNotThrow(() -> validator.validate(
                "<p>{{#label}}label{{/label}}{{#customer}}{{name}}{{/customer}}"
                        + "{{^emptyObject}}empty{{/emptyObject}}{{/}}</p>",
                "{\"label\":\"present\",\"customer\":{\"name\":\"Ada\"},\"emptyObject\":{}}"));
    }

    @Test
    void reportsCircularMapSerializationAsInvalidRequestData() {
        java.util.Map<String, Object> circular = new java.util.HashMap<>();
        circular.put("self", circular);
        assertThrows(com.growfin.document_generation.exception.InvalidTemplateDataException.class,
                () -> validator.validate("<p/>", circular, com.growfin.document_generation.entity.TemplateType.CERTIFICATE));
    }

    @Test
    void mapsNonFatalSaxErrorsToReadableXhtmlValidationErrors() {
        String property = "javax.xml.parsers.SAXParserFactory";
        String previous = System.getProperty(property);
        try {
            System.setProperty(property, ErrorCallbackSaxParserFactory.class.getName());

            TemplateValidationException failure = assertThrows(TemplateValidationException.class,
                    () -> validator.validate("<p/>", "{}"));

            assertTrue(failure.getMessage().contains("well-formed XHTML"));
            assertTrue(failure.getErrors().get("html").contains("Malformed XHTML"));
        } finally {
            restoreProperty(property, previous);
        }
    }

    @Test
    void mapsParserConfigurationFailuresWithoutExposingParserDetails() {
        String property = "javax.xml.parsers.SAXParserFactory";
        String previous = System.getProperty(property);
        try {
            System.setProperty(property, FailingSaxParserFactory.class.getName());

            TemplateValidationException failure = assertThrows(TemplateValidationException.class,
                    () -> validator.validate("<p/>", "{}"));

            assertEquals("Template HTML could not be validated as XHTML", failure.getMessage());
            assertEquals("XHTML validation failed", failure.getErrors().get("html"));
        } finally {
            restoreProperty(property, previous);
        }
    }

    private static void restoreProperty(String property, String previous) {
        if (previous == null) {
            System.clearProperty(property);
        } else {
            System.setProperty(property, previous);
        }
    }

    /** SAX provider that deterministically reports a nonfatal parser error. */
    public static final class ErrorCallbackSaxParserFactory extends SAXParserFactory {
        public ErrorCallbackSaxParserFactory() {}

        @Override
        public SAXParser newSAXParser() {
            return new ErrorCallbackSaxParser();
        }

        @Override
        public void setFeature(String name, boolean value) {}

        @Override
        public boolean getFeature(String name) {
            return false;
        }
    }

    /** SAX provider that deterministically fails secure feature configuration. */
    public static final class FailingSaxParserFactory extends SAXParserFactory {
        public FailingSaxParserFactory() {}

        @Override
        public SAXParser newSAXParser() {
            return new ErrorCallbackSaxParser();
        }

        @Override
        public void setFeature(String name, boolean value) throws ParserConfigurationException {
            throw new ParserConfigurationException("simulated parser configuration failure");
        }

        @Override
        public boolean getFeature(String name) {
            return false;
        }
    }

    private static final class ErrorCallbackSaxParser extends SAXParser {
        private final XMLReader reader = new XMLFilterImpl() {
            @Override
            public void parse(InputSource input) throws IOException, SAXException {
                getErrorHandler().error(new SAXParseException("simulated nonfatal SAX error", null));
            }
        };

        @Override
        public Parser getParser() throws SAXException {
            throw new SAXException("Legacy SAX parser API is unused");
        }

        @Override
        public XMLReader getXMLReader() {
            return reader;
        }

        @Override
        public boolean isNamespaceAware() {
            return true;
        }

        @Override
        public boolean isValidating() {
            return false;
        }

        @Override
        public void setProperty(String name, Object value) throws SAXNotRecognizedException {
            throw new SAXNotRecognizedException(name);
        }

        @Override
        public Object getProperty(String name) throws SAXNotRecognizedException {
            throw new SAXNotRecognizedException(name);
        }
    }
}
