package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.config.JwtSecurityProperties;
import com.growfin.document_generation.entity.UserRole;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

@ExtendWith(MockitoExtension.class)
class JwtTokenServiceTest {

    @Mock
    private JwtEncoder jwtEncoder;

    @Test
    void issuesSignedTokenWithConfiguredLifetimeAndExpectedClaims() {
        Duration ttl = Duration.ofMinutes(15);
        JwtSecurityProperties properties = new JwtSecurityProperties(
                "test-user", "not-used-by-token-service", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", ttl);
        when(jwtEncoder.encode(any(JwtEncoderParameters.class)))
                .thenReturn(Jwt.withTokenValue("signed.jwt.value")
                        .header("alg", "HS256")
                        .claim("sub", "test-user")
                        .issuedAt(Instant.now())
                        .expiresAt(Instant.now().plus(ttl))
                        .build());
        JwtTokenService service = new JwtTokenService(jwtEncoder, properties);

        JwtTokenService.IssuedToken issued = service.issueFor("test-user", UserRole.ADMIN);

        assertEquals("signed.jwt.value", issued.value());
        assertEquals(900, issued.expiresInSeconds());
        ArgumentCaptor<JwtEncoderParameters> parameters = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(jwtEncoder).encode(parameters.capture());
        var claims = parameters.getValue().getClaims();
        assertEquals("document-generation", claims.getClaim("iss"));
        assertEquals("test-user", claims.getSubject());
        assertEquals("documents", claims.getClaim("scope"));
        assertEquals("ADMIN", claims.getClaim("role"));
        assertEquals(UserRole.ADMIN, issued.role());
        assertEquals(ttl, Duration.between(claims.getIssuedAt(), claims.getExpiresAt()));
    }
}
