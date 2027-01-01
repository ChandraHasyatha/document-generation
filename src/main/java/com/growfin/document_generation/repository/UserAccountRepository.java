package com.growfin.document_generation.repository;

import com.growfin.document_generation.entity.UserAccount;
import com.growfin.document_generation.entity.UserRole;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

    boolean existsByUsername(String username);

    long countByRole(UserRole role);

    List<UserAccount> findAllByOrderByUsernameAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from UserAccount account where account.role = :role")
    List<UserAccount> findAllByRoleForUpdate(@Param("role") UserRole role);
}
