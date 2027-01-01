package com.growfin.document_generation.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.growfin.document_generation.entity.UserAccount;
import com.growfin.document_generation.entity.UserRole;
import com.growfin.document_generation.exception.UserDeletionNotAllowedException;
import com.growfin.document_generation.repository.UserAccountRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserManagementServiceImplTest {

    @Mock
    private UserAccountRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserManagementServiceImpl service;

    @Test
    void refusesDeletionWhenOnlyOneAdminRemains() {
        UserAccount lastAdmin = new UserAccount("last-admin", "encoded", UserRole.ADMIN);
        when(userRepository.findById(7L)).thenReturn(Optional.of(lastAdmin));
        when(userRepository.findAllByRoleForUpdate(UserRole.ADMIN)).thenReturn(List.of(lastAdmin));

        assertThrows(UserDeletionNotAllowedException.class, () -> service.deleteUser(7L, "different-admin"));

        verify(userRepository, never()).delete(lastAdmin);
    }

    @Test
    void refusesDeletingSignedInAccountBeforeAnyRepositoryDelete() {
        UserAccount currentAdmin = new UserAccount("current-admin", "encoded", UserRole.ADMIN);
        when(userRepository.findById(8L)).thenReturn(Optional.of(currentAdmin));

        assertThrows(UserDeletionNotAllowedException.class, () -> service.deleteUser(8L, "current-admin"));

        verify(userRepository, never()).findAllByRoleForUpdate(UserRole.ADMIN);
        verify(userRepository, never()).delete(currentAdmin);
    }
}
