package org.example.systemmanagement.repository;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByUsername(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByNationalId(String nationalId);

    Optional<AppUser> findByNationalId(String nationalId);

    Optional<AppUser> findByResetToken(String resetToken);

    List<AppUser> findByManagerIdAndRole(Long managerId, UserRole role);

    List<AppUser> findByRole(UserRole role);
}
