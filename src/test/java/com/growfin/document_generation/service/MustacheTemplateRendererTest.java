package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.growfin.document_generation.exception.InvalidTemplateDataException;
import com.growfin.document_generation.exception.InvalidTemplateException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class MustacheTemplateRendererTest {

    private MustacheTemplateRenderer renderer;

    @BeforeEach
    void setUp() {
        renderer = new MustacheTemplateRenderer(new ObjectMapper());
    }

    @Test
    void rendersNestedAndEscapedValuesAndLeavesMissingValuesEmpty() {
        String result = renderer.render(
                "<p>{{customer.name}}|{{missing}}|{{unsafe}}</p>",
                "",
                "{\"customer\":{\"name\":\"A & B\"},\"unsafe\":\"<script>\"}");

        assertEquals("<html><head><meta charset=\"UTF-8\"/></head><body><p>A &amp; B||&lt;script&gt;</p></body></html>", result);
    }

    @Test
    void rendersRepeatingSectionsAndResolvesParentContextValues() {
        String result = renderer.render(
                "<ul>{{#items}}<li>{{title}}: {{name}} x {{quantity}}</li>{{/items}}</ul>",
                "",
                "{\"title\":\"Invoice\",\"items\":[{\"name\":\"Paper\",\"quantity\":2},{\"name\":\"Pen\",\"quantity\":3}]}");

        assertEquals(
                "<html><head><meta charset=\"UTF-8\"/></head><body><ul><li>Invoice: Paper x 2</li>"
                        + "<li>Invoice: Pen x 3</li></ul></body></html>",
                result);
    }

    @Test
    void injectsCssIntoHeadOrWrapsHtmlFragments() {
        String result = renderer.render("<p>{{name}}</p>", "p { color: black; }", "{\"name\":\"Invoice\"}");

        assertTrue(result.startsWith("<html><head><meta charset=\"UTF-8\"/><style"));
        assertTrue(result.contains("p { color: black; }"));
        assertTrue(result.endsWith("</body></html>"));
    }

    @Test
    void wrapsHtmlFragmentsWhenNoCssIsProvided() {
        String result = renderer.render("<p>{{name}}</p>", "", "{\"name\":\"Invoice\"}");

        assertTrue(result.startsWith("<html><head><meta charset=\"UTF-8\"/></head><body>"));
        assertTrue(result.endsWith("</body></html>"));
    }

    @Test
    void rejectsMalformedJsonAndNonObjectData() {
        assertThrows(InvalidTemplateDataException.class,
                () -> renderer.render("<p>{{name}}</p>", "", "{broken"));
        assertThrows(InvalidTemplateDataException.class,
                () -> renderer.render("<p>{{name}}</p>", "", "[1,2]"));
    }

    @Test
    void rejectsUnclosedTemplateSections() {
        assertThrows(InvalidTemplateException.class,
                () -> renderer.render("{{#items}}<p>{{name}}</p>", "", "{\"items\":[{\"name\":\"Pen\"}]}"));
    }
}
