package com.growfin.document_generation.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds, String role) {
}
