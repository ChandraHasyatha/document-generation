package com.growfin.document_generation.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

class SecurityConfigCorsConfigurationTest {

    private final SecurityConfig securityConfig = new SecurityConfig();

    @Test
    void productionAllowsOnlyTheConfiguredFrontendOrigin() {
        CorsConfigurationSource source = securityConfig.corsConfigurationSource(
                "https://document-studio.example", false);

        assertEquals(List.of("https://document-studio.example"), configuredOrigins(source));
    }

    @Test
    void localDevelopmentAddsLocalViteOriginWithoutWildcard() {
        CorsConfigurationSource source = securityConfig.corsConfigurationSource(
                "https://document-studio.example", true);

        assertEquals(List.of("https://document-studio.example", "http://localhost:5173"), configuredOrigins(source));
    }

    @Test
    void productionWithNoConfiguredOriginAllowsNoOrigins() {
        CorsConfigurationSource source = securityConfig.corsConfigurationSource("", false);

        assertEquals(List.of(), configuredOrigins(source));
    }

    private List<String> configuredOrigins(CorsConfigurationSource source) {
        CorsConfiguration configuration = source.getCorsConfiguration(
                new MockHttpServletRequest("GET", "/api/templates"));
        return configuration == null ? List.of() : configuration.getAllowedOrigins();
    }
}
