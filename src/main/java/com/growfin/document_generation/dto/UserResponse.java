package com.growfin.document_generation.dto;

import com.growfin.document_generation.entity.UserRole;
import java.time.LocalDateTime;

public record UserResponse(Long id, String username, UserRole role, LocalDateTime createdAt) {
}
