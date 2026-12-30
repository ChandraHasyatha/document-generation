package com.growfin.document_generation.service;

import com.growfin.document_generation.exception.InvalidTemplateDataException;
import com.growfin.document_generation.exception.InvalidTemplateException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Lightweight Mustache-style renderer supporting escaped values and sections. */
@Component
public class MustacheTemplateRenderer implements TemplateRenderer {

    private static final Pattern TAG_PATTERN = Pattern.compile("\\{\\{\\s*([#/!^]?)\\s*([^{}]*?)\\s*}}", Pattern.DOTALL);
    private static final Pattern HTML_ROOT_PATTERN = Pattern.compile("(?is)<html(?:\\s[^>]*)?>");
    private static final Pattern HEAD_CLOSE_PATTERN = Pattern.compile("(?i)</head\\s*>");

    private final ObjectMapper objectMapper;

    public MustacheTemplateRenderer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String render(String html, String css, String jsonData) {
        if (html == null || html.isBlank()) {
            throw new InvalidTemplateException("Template HTML must not be empty");
        }
        JsonNode root = parseJsonObject(jsonData);
        String renderedHtml = renderFragment(html, new ArrayList<>(List.of(root)));
        return addStylesheet(renderedHtml, css == null ? "" : css);
    }

    private JsonNode parseJsonObject(String jsonData) {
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

    private String renderFragment(String template, List<JsonNode> contexts) {
        Matcher matcher = TAG_PATTERN.matcher(template);
        StringBuilder result = new StringBuilder(template.length());
        int cursor = 0;

        while (matcher.find(cursor)) {
            result.append(template, cursor, matcher.start());
            String marker = matcher.group(1);
            String name = matcher.group(2).trim();
            if (name.isEmpty()) {
                throw new InvalidTemplateException("Template contains an empty Mustache tag");
            }

            if ("!".equals(marker)) {
                cursor = matcher.end();
                continue;
            }
            if ("/".equals(marker)) {
                throw new InvalidTemplateException("Template contains an unmatched section close: " + name);
            }
            if ("#".equals(marker) || "^".equals(marker)) {
                SectionBoundary boundary = findSectionEnd(template, matcher.end(), name);
                if (boundary == null) {
                    throw new InvalidTemplateException("Template section is not closed: " + name);
                }
                String body = template.substring(matcher.end(), boundary.start());
                renderSection(result, marker, name, body, contexts);
                cursor = boundary.end();
                continue;
            }

            result.append(escapeHtml(stringValue(resolve(name, contexts))));
            cursor = matcher.end();
        }

        result.append(template, cursor, template.length());
        return result.toString();
    }

    private void renderSection(StringBuilder result, String marker, String name, String body, List<JsonNode> contexts) {
        JsonNode value = resolve(name, contexts);
        boolean truthy = isTruthy(value);
        if ("^".equals(marker)) {
            if (!truthy) {
                result.append(renderFragment(body, contexts));
            }
            return;
        }
        if (!truthy) {
            return;
        }

        if (value.isArray()) {
            for (JsonNode item : value) {
                contexts.add(item);
                result.append(renderFragment(body, contexts));
                contexts.removeLast();
            }
        } else if (value.isObject() || value.isTextual()) {
            contexts.add(value);
            result.append(renderFragment(body, contexts));
            contexts.removeLast();
        } else {
            result.append(renderFragment(body, contexts));
        }
    }

    private SectionBoundary findSectionEnd(String template, int from, String sectionName) {
        Matcher matcher = TAG_PATTERN.matcher(template);
        matcher.region(from, template.length());
        int depth = 1;
        while (matcher.find()) {
            String marker = matcher.group(1);
            String name = matcher.group(2).trim();
            if (!sectionName.equals(name)) {
                continue;
            }
            if ("#".equals(marker) || "^".equals(marker)) {
                depth++;
            } else if ("/".equals(marker) && --depth == 0) {
                return new SectionBoundary(matcher.start(), matcher.end());
            }
        }
        return null;
    }

    private JsonNode resolve(String expression, List<JsonNode> contexts) {
        if (".".equals(expression)) {
            return contexts.getLast();
        }
        String[] properties = expression.split("\\.");
        for (int contextIndex = contexts.size() - 1; contextIndex >= 0; contextIndex--) {
            JsonNode value = contexts.get(contextIndex);
            for (String property : properties) {
                value = value != null && value.isObject() ? value.get(property) : null;
                if (value == null || value.isNull()) {
                    break;
                }
            }
            if (value != null && !value.isNull()) {
                return value;
            }
        }
        return null;
    }

    private boolean isTruthy(JsonNode value) {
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

    private String stringValue(JsonNode value) {
        return value == null || value.isNull() || value.isObject() || value.isArray() ? "" : value.asString();
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;")
                .replace("/", "&#x2F;")
                .replace("`", "&#x60;")
                .replace("=", "&#x3D;");
    }

    private String addStylesheet(String html, String css) {
        String style = css.isBlank() ? "" : "<style type=\"text/css\">\n" + css + "\n</style>";
        Matcher headClose = HEAD_CLOSE_PATTERN.matcher(html);
        if (headClose.find()) {
            return style.isEmpty() ? html : headClose.replaceFirst(Matcher.quoteReplacement(style + headClose.group()));
        }

        Matcher htmlRoot = HTML_ROOT_PATTERN.matcher(html);
        if (htmlRoot.find()) {
            return style.isEmpty()
                    ? html
                    : htmlRoot.replaceFirst(Matcher.quoteReplacement(htmlRoot.group() + "<head>" + style + "</head>"));
        }
        return "<html><head><meta charset=\"UTF-8\"/>" + style + "</head><body>" + html + "</body></html>";
    }

    private record SectionBoundary(int start, int end) {
    }
}
