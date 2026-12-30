package com.growfin.document_generation.service;

/** Renders a stored HTML/CSS template with caller-provided JSON data. */
public interface TemplateRenderer {
    String render(String html, String css, String jsonData);
}
