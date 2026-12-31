package com.growfin.document_generation.service;

import com.growfin.document_generation.exception.InvalidTemplateDataException;
import com.growfin.document_generation.exception.TemplateValidationException;
import com.growfin.document_generation.entity.TemplateType;
import java.io.StringReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.SAXParserFactory;
import org.springframework.stereotype.Component;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Shared XHTML and Mustache data validator used before save and rendering operations. */
@Component
public class TemplateValidationService {

    private static final Pattern TAG = Pattern.compile("\\{\\{\\s*([#/!^]?)\\s*([^{}]*?)\\s*}}");
    private static final Pattern OPTIONAL = Pattern.compile("(?i)^optional\\s*:\\s*(.+)$");

    private final ObjectMapper objectMapper;
    private final InvoiceDataCalculator invoiceDataCalculator;

    public TemplateValidationService(ObjectMapper objectMapper, InvoiceDataCalculator invoiceDataCalculator) {
        this.objectMapper = objectMapper;
        this.invoiceDataCalculator = invoiceDataCalculator;
    }

    public void validate(String html, String jsonData) {
        validateXhtml(html);
        JsonNode root = parseObject(jsonData);
        validatePlaceholders(html, root);
    }

    /** Validates and returns derived invoice data for rendering without changing the original request snapshot. */
    public String validateAndPrepare(String html, String jsonData, TemplateType type) {
        String prepared = invoiceDataCalculator.prepare(type, jsonData);
        validate(html, prepared);
        return prepared;
    }

    /** Draft preview uses the item array to identify invoice data because its request remains template-ID-free. */
    public String validateAndPrepareDraft(String html, String jsonData) {
        String prepared = invoiceDataCalculator.prepareDraft(jsonData);
        validate(html, prepared);
        return prepared;
    }

    public void validate(String html, Map<String, ?> data, TemplateType type) {
        try {
            validateAndPrepare(html, objectMapper.writeValueAsString(data), type);
        } catch (JacksonException exception) {
            throw new InvalidTemplateDataException("Template data could not be serialized", exception);
        }
    }

    public void validate(String html, Map<String, ?> data) {
        validateXhtml(html);
        if (data == null || data.isEmpty()) {
            throw new InvalidTemplateDataException("Template data must be a non-empty JSON object");
        }
        validatePlaceholders(html, objectMapper.valueToTree(data));
    }

    private void validateXhtml(String html) {
        if (html == null || html.isBlank()) {
            fail("Template HTML is required", Map.of("html", "Template HTML is required"));
        }
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            var reader = factory.newSAXParser().getXMLReader();
            reader.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
            reader.setContentHandler(new DefaultHandler());
            reader.setErrorHandler(new DefaultHandler() {
                @Override
                public void fatalError(SAXParseException exception) throws SAXParseException {
                    throw exception;
                }

                @Override
                public void error(SAXParseException exception) throws SAXParseException {
                    throw exception;
                }
            });
            reader.parse(new InputSource(new StringReader(html)));
        } catch (SAXParseException exception) {
            String location = " (line " + exception.getLineNumber() + ", column " + exception.getColumnNumber() + ")";
            fail("Template HTML is not well-formed XHTML" + location + ": " + safeParserMessage(exception),
                    Map.of("html", "Malformed XHTML" + location));
        } catch (Exception exception) {
            fail("Template HTML could not be validated as XHTML", Map.of("html", "XHTML validation failed"));
        }
    }

    private String safeParserMessage(SAXParseException exception) {
        String message = exception.getMessage();
        return message == null ? "Invalid XML structure" : message.replaceAll("[\\r\\n]+", " ");
    }

    private JsonNode parseObject(String jsonData) {
        if (jsonData == null || jsonData.isBlank()) {
            throw new InvalidTemplateDataException("Template data must be a JSON object");
        }
        try {
            JsonNode root = objectMapper.readTree(jsonData);
            if (root == null || !root.isObject()) {
                throw new InvalidTemplateDataException("Template data must be a JSON object");
            }
            return root;
        } catch (JacksonException exception) {
            throw new InvalidTemplateDataException("Template data contains malformed JSON", exception);
        }
    }

    private void validatePlaceholders(String html, JsonNode root) {
        Set<String> optional = new HashSet<>();
        Matcher comments = TAG.matcher(html);
        while (comments.find()) {
            if ("!".equals(comments.group(1))) {
                Matcher declaration = OPTIONAL.matcher(comments.group(2).trim());
                if (declaration.matches()) {
                    optional.add(declaration.group(1).trim());
                }
            }
        }
        List<String> missing = new ArrayList<>();
        validateFragment(html, new ArrayDeque<>(List.of(root)), optional, missing);
        if (!missing.isEmpty()) {
            List<String> unique = missing.stream().distinct().toList();
            Map<String, String> errors = unique.stream().collect(java.util.stream.Collectors.toMap(
                    value -> "placeholders." + value, value -> "Required value is missing: " + value,
                    (first, second) -> first, java.util.LinkedHashMap::new));
            fail("Template data is missing required placeholder(s): " + String.join(", ", unique), errors);
        }
    }

    private void validateFragment(
            String fragment, Deque<JsonNode> contexts, Set<String> optional, List<String> missing) {
        Matcher matcher = TAG.matcher(fragment);
        while (matcher.find()) {
            String marker = matcher.group(1);
            String name = matcher.group(2).trim();
            if (name.isEmpty() || "!".equals(marker) || "/".equals(marker)) {
                continue;
            }
            if ("#".equals(marker) || "^".equals(marker)) {
                int closeStart = findSectionClose(fragment, matcher.end(), name);
                if (closeStart < 0) {
                    missing.add("section " + name + " (unclosed section)");
                    continue;
                }
                int closeEnd = findSectionCloseEnd(fragment, closeStart);
                JsonNode value = resolve(name, contexts);
                if (value == null && !optional.contains(name) && "#".equals(marker)) {
                    missing.add(name);
                } else if ("#".equals(marker) && value != null && value.isArray()) {
                    for (JsonNode item : value) {
                        contexts.addLast(item);
                        validateFragment(fragment.substring(matcher.end(), closeStart), contexts, optional, missing);
                        contexts.removeLast();
                    }
                } else if ("#".equals(marker) && value != null && (value.isObject() || value.isTextual())) {
                    contexts.addLast(value);
                    validateFragment(fragment.substring(matcher.end(), closeStart), contexts, optional, missing);
                    contexts.removeLast();
                } else if ("^".equals(marker) && !truthy(value)) {
                    validateFragment(fragment.substring(matcher.end(), closeStart), contexts, optional, missing);
                } else if ("#".equals(marker) && truthy(value)) {
                    validateFragment(fragment.substring(matcher.end(), closeStart), contexts, optional, missing);
                }
                matcher.region(closeEnd, fragment.length());
                continue;
            }
            if (!optional.contains(name) && resolve(name, contexts) == null) {
                missing.add(name);
            }
        }
    }

    private int findSectionClose(String fragment, int from, String sectionName) {
        Matcher matcher = TAG.matcher(fragment);
        matcher.region(from, fragment.length());
        int depth = 1;
        while (matcher.find()) {
            if (sectionName.equals(matcher.group(2).trim())) {
                if ("#".equals(matcher.group(1)) || "^".equals(matcher.group(1))) {
                    depth++;
                } else if ("/".equals(matcher.group(1)) && --depth == 0) {
                    return matcher.start();
                }
            }
        }
        return -1;
    }

    private int findSectionCloseEnd(String fragment, int closeStart) {
        return fragment.indexOf("}}", closeStart) + 2;
    }

    private JsonNode resolve(String expression, Deque<JsonNode> contexts) {
        if (".".equals(expression)) {
            return contexts.peekLast();
        }
        String[] path = expression.split("\\.");
        var iterator = contexts.descendingIterator();
        while (iterator.hasNext()) {
            JsonNode value = iterator.next();
            for (String property : path) {
                value = value != null && value.isObject() ? value.get(property) : null;
                if (value == null || value.isNull()) {
                    break;
                }
            }
            if (value != null && !value.isNull() && !value.isMissingNode()) {
                return value;
            }
        }
        return null;
    }

    private boolean truthy(JsonNode value) {
        if (value == null || value.isNull() || value.isMissingNode()) {
            return false;
        }
        if (value.isBoolean()) {
            return value.booleanValue();
        }
        if (value.isTextual()) {
            return !value.textValue().isEmpty();
        }
        if (value.isArray() || value.isObject()) {
            return !value.isEmpty();
        }
        return !value.isNumber() || value.doubleValue() != 0;
    }

    private void fail(String message, Map<String, String> errors) {
        throw new TemplateValidationException(message, errors);
    }
}
