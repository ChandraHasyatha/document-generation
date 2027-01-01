package com.growfin.document_generation.service;

import com.growfin.document_generation.dto.CreateUserRequest;
import com.growfin.document_generation.dto.UserResponse;
import com.growfin.document_generation.entity.UserAccount;
import com.growfin.document_generation.entity.UserRole;
import com.growfin.document_generation.exception.DuplicateUsernameException;
import com.growfin.document_generation.exception.UserDeletionNotAllowedException;
import com.growfin.document_generation.exception.UserNotFoundException;
import com.growfin.document_generation.repository.UserAccountRepository;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserManagementServiceImpl implements UserManagementService {

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserManagementServiceImpl(UserAccountRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        return userRepository.findAllByOrderByUsernameAsc().stream()
                .map(UserManagementServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new DuplicateUsernameException(username);
        }

        UserAccount account = new UserAccount(
                username, passwordEncoder.encode(request.password()), request.role());
        try {
            return toResponse(userRepository.saveAndFlush(account));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateUsernameException(username);
        }
    }

    @Override
    @Transactional
    public void deleteUser(Long id, String currentUsername) {
        UserAccount account = userRepository.findById(id).orElseThrow(() -> new UserNotFoundException(id));
        if (account.getUsername().equals(currentUsername)) {
            throw new UserDeletionNotAllowedException("You cannot delete the currently signed-in account");
        }
        if (account.getRole() == UserRole.ADMIN) {
            List<UserAccount> admins = userRepository.findAllByRoleForUpdate(UserRole.ADMIN);
            if (admins.size() <= 1) {
                throw new UserDeletionNotAllowedException("The last remaining admin account cannot be deleted");
            }
        }
        userRepository.delete(account);
    }

    private static UserResponse toResponse(UserAccount account) {
        return new UserResponse(account.getId(), account.getUsername(), account.getRole(), account.getCreatedAt());
    }
}
