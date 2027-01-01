package com.growfin.document_generation.service;

import com.growfin.document_generation.config.JwtSecurityProperties;
import com.growfin.document_generation.entity.UserAccount;
import com.growfin.document_generation.entity.UserRole;
import com.growfin.document_generation.repository.UserAccountRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first database admin from the existing environment-configured bootstrap account. */
@Component
public class InitialAdminUserInitializer implements ApplicationRunner {

    private final UserAccountRepository userRepository;
    private final JwtSecurityProperties securityProperties;
    private final PasswordEncoder passwordEncoder;

    public InitialAdminUserInitializer(
            UserAccountRepository userRepository,
            JwtSecurityProperties securityProperties,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.securityProperties = securityProperties;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.countByRole(UserRole.ADMIN) > 0) {
            return;
        }

        UserAccount bootstrapAccount = userRepository.findByUsername(securityProperties.username())
                .orElseGet(() -> new UserAccount(
                        securityProperties.username(),
                        passwordEncoder.encode(securityProperties.password()),
                        UserRole.ADMIN));
        bootstrapAccount.setRole(UserRole.ADMIN);
        try {
            userRepository.saveAndFlush(bootstrapAccount);
        } catch (DataIntegrityViolationException exception) {
            if (userRepository.countByRole(UserRole.ADMIN) == 0) {
                throw exception;
            }
        }
    }
}
