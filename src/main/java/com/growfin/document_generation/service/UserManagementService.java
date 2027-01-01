package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.CreateUserRequest;
import com.growfin.document_generation.dto.UserResponse;
import java.util.List;

public interface UserManagementService {
    List<UserResponse> listUsers();

    UserResponse createUser(CreateUserRequest request);

    void deleteUser(Long id, String currentUsername);
}
