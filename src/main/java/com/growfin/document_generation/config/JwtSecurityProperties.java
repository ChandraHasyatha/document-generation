package com.growfin.document_generation.config;

import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security")
public record JwtSecurityProperties(
        String username,
        String password,
        String secretBase64,
        Duration accessTokenTtl) {

    public SecretKey signingKey() {
        byte[] secret;
        try {
            secret = Base64.getDecoder().decode(secretBase64);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("APP_JWT_SECRET_BASE64 must contain a Base64-encoded secret", exception);
        }
        if (secret.length < 32) {
            throw new IllegalStateException("APP_JWT_SECRET_BASE64 must decode to at least 32 bytes");
        }
        return new SecretKeySpec(secret, "HmacSHA256");
    }

    public void validate() {
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("APP_AUTH_USERNAME must be configured");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("APP_AUTH_PASSWORD must be configured");
        }
        if (accessTokenTtl == null || accessTokenTtl.isZero() || accessTokenTtl.isNegative()) {
            throw new IllegalStateException("APP_JWT_ACCESS_TOKEN_TTL must be a positive duration");
        }
        signingKey();
    }
}
