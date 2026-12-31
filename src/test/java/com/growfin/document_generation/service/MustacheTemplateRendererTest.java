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

    @Test
    void validatesNullInputsAndSectionSyntax() {
        assertThrows(InvalidTemplateException.class, () -> renderer.render(null, "", "{}"));
        assertThrows(InvalidTemplateException.class, () -> renderer.render("{{/items}}", "", "{}"));
        assertThrows(InvalidTemplateException.class, () -> renderer.render("{{ }}", "", "{}"));
        assertThrows(InvalidTemplateDataException.class, () -> renderer.render("<p/>", "", null));
        assertThrows(InvalidTemplateDataException.class, () -> renderer.render("<p/>", "", "[]"));
    }

    @Test
    void supportsTruthyFalseyNestedAndInvertedSections() {
        String result = renderer.render(
                "<html><head></head><body>{{#customer}}{{name}}{{/customer}}|"
                        + "{{#enabled}}yes{{/enabled}}{{^enabled}}no{{/enabled}}|"
                        + "{{^items}}none{{/items}}{{#count}}count{{/count}}{{#zero}}bad{{/zero}}|"
                        + "{{#items}}{{.}}{{/items}}</body></html>", null,
                "{\"customer\":{\"name\":\"Ada\"},\"enabled\":false,\"items\":[\"a\",\"b\"],\"count\":2,\"zero\":0}");
        assertTrue(result.contains("Ada"));
        assertTrue(result.contains("no"));
        assertTrue(result.contains("count"));
        assertTrue(result.contains("ab"));
        assertTrue(!result.contains("bad"));
        assertTrue(result.contains("<head></head>"));
    }

    @Test
    void wrapsRootHtmlWithoutHeadAndSkipsMustacheComments() {
        String output = renderer.render("<html lang='en'><body>{{! ignored }}{{name}}</body></html>", "body{}", "{\"name\":\"A\"}");
        assertTrue(output.contains("<html lang='en'><head><style type=\"text/css\">"));
        assertTrue(output.contains("<body>A</body>"));
    }

    @Test
    void closesNestedSameNameSectionsAndAddsCssToAnExistingHead() {
        String output = renderer.render(
                "<html><head><title>T</title></head><body>{{#items}}[{{#items}}{{.}}{{/items}}]{{/items}}</body></html>",
                "p { color: red; }", "{\"items\":[{\"items\":[\"x\",\"y\"]}]}" );
        assertTrue(output.contains("<style type=\"text/css\">"));
        assertTrue(output.contains("[xy]"));
        assertTrue(output.indexOf("<style") < output.indexOf("</head>"));
    }

    @Test
    void falseyValuesAndEmptyArraysOrObjectsControlSections() {
        String output = renderer.render(
                "{{#falseValue}}bad{{/falseValue}}{{#emptyText}}bad{{/emptyText}}"
                        + "{{^emptyArray}}array{{/emptyArray}}{{^emptyObject}}object{{/emptyObject}}"
                        + "{{#nonzero}}number{{/nonzero}}{{#label}}text{{/label}}",
                "", "{\"falseValue\":false,\"emptyText\":\"\",\"emptyArray\":[],\"emptyObject\":{},\"nonzero\":1,\"label\":\"present\"}");
        assertTrue(output.contains("array")); assertTrue(output.contains("object"));
        assertTrue(output.contains("number")); assertTrue(!output.contains("bad"));
        assertTrue(output.contains("text"));
    }

    @Test
    void rendersNullAndEmptyStringAsFalseyForInvertedSections() {
        String output = renderer.render(
                "{{^missing}}null{{/missing}}{{^empty}}empty{{/empty}}{{#missing}}bad{{/missing}}",
                "", "{\"missing\":null,\"empty\":\"\"}");
        assertTrue(output.contains("nullempty"));
        assertTrue(!output.contains("bad"));
    }

    @Test
    void resolvesPathsAgainstEarlierContextWhenCurrentContextCannotTraverse() {
        String output = renderer.render(
                "{{#items}}{{scalar.value}}/{{customer.name}}/{{.}}{{/items}}", "",
                "{\"customer\":{\"name\":\"Ada\"},\"scalar\":7,\"items\":[{\"scalar\":\"text\"}]} ");
        assertTrue(output.contains("/Ada"));
    }
}
