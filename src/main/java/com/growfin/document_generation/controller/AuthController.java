package com.growfin.document_generation.controller;

import com.growfin.document_generation.dto.LoginRequest;
import com.growfin.document_generation.dto.LoginResponse;
import com.growfin.document_generation.entity.UserRole;
import com.growfin.document_generation.exception.ApiError;
import com.growfin.document_generation.service.JwtTokenService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenService tokenService;

    public AuthController(AuthenticationManager authenticationManager, JwtTokenService tokenService) {
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        } catch (AuthenticationException exception) {
            ApiError error = new ApiError(
                    Instant.now(), HttpStatus.UNAUTHORIZED.value(), HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                    "Invalid username or password", Map.of());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(error);
        }

        UserRole role = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> UserRole.valueOf(authority.substring("ROLE_".length())))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Authenticated account has no application role"));
        JwtTokenService.IssuedToken issuedToken = tokenService.issueFor(authentication.getName(), role);
        return ResponseEntity.ok(new LoginResponse(
                issuedToken.value(), "Bearer", issuedToken.expiresInSeconds(), role.name()));
    }
}
