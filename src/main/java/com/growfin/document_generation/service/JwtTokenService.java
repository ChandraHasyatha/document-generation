package com.growfin.document_generation.service;

import com.growfin.document_generation.config.JwtSecurityProperties;
import com.growfin.document_generation.entity.UserRole;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final JwtSecurityProperties properties;

    public JwtTokenService(JwtEncoder jwtEncoder, JwtSecurityProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
    }

    public IssuedToken issueFor(String username, UserRole role) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("document-generation")
                .subject(username)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("scope", "documents")
                .claim("role", role.name())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new IssuedToken(token, properties.accessTokenTtl().toSeconds(), role);
    }

    public record IssuedToken(String value, long expiresInSeconds, UserRole role) {
    }
}
