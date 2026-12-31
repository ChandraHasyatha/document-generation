package com.growfin.document_generation.config;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtSecurityPropertiesTest {
    private static final String VALID_KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void createsHmacKeyAndAcceptsValidConfiguration() {
        JwtSecurityProperties properties = properties("user", "password", VALID_KEY, Duration.ofMinutes(5));
        assertEquals("HmacSHA256", properties.signingKey().getAlgorithm());
        assertDoesNotThrow(properties::validate);
    }

    @Test
    void rejectsMalformedOrShortSigningKeys() {
        assertThrows(IllegalStateException.class, () -> properties("u", "p", "!bad", Duration.ofMinutes(1)).signingKey());
        assertThrows(IllegalStateException.class,
                () -> properties("u", "p", Base64.getEncoder().encodeToString(new byte[31]), Duration.ofMinutes(1)).signingKey());
    }

    @Test
    void validatesRequiredCredentialsAndPositiveTokenTtl() {
        assertThrows(IllegalStateException.class, () -> properties(" ", "p", VALID_KEY, Duration.ofMinutes(1)).validate());
        assertThrows(IllegalStateException.class, () -> properties("u", null, VALID_KEY, Duration.ofMinutes(1)).validate());
        assertThrows(IllegalStateException.class, () -> properties("u", "p", VALID_KEY, null).validate());
        assertThrows(IllegalStateException.class, () -> properties("u", "p", VALID_KEY, Duration.ZERO).validate());
        assertThrows(IllegalStateException.class, () -> properties("u", "p", VALID_KEY, Duration.ofSeconds(-1)).validate());
    }

    private JwtSecurityProperties properties(String username, String password, String key, Duration ttl) {
        return new JwtSecurityProperties(username, password, key, ttl);
    }
}
