package org.example.systemmanagement.service;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.exception.ApiException;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.web.dto.CreateUserRequest;
import org.example.systemmanagement.web.dto.UserSummaryResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserAdminService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserAdminService(AppUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listUsers() {
        return userRepository.findAll().stream()
                .sorted((a, b) -> a.getUsername().compareToIgnoreCase(b.getUsername()))
                .map(UserSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listManagers() {
        return userRepository.findByRole(UserRole.MANAGER).stream()
                .map(UserSummaryResponse::from)
                .toList();
    }

    @Transactional
    public UserSummaryResponse register(CreateUserRequest request) {
        if (userRepository.existsByUsername(request.username().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "Username already exists");
        }
        if (request.nationalId() != null && !request.nationalId().isBlank()
                && userRepository.existsByNationalId(request.nationalId().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "National ID already exists");
        }
        if (request.role() == UserRole.EMPLOYEE && request.managerId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Employees must have a managerId");
        }

        AppUser user = new AppUser();
        user.setUsername(request.username().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setNationalId(blankToNull(request.nationalId()));
        user.setRole(request.role());
        user.setDepartment(blankToNull(request.department()));
        user.setJobTitle(blankToNull(request.jobTitle()));
        user.setEmail(blankToNull(request.email()));
        user.setAnnualBalance(request.annualBalance() != null ? request.annualBalance() : 26);
        user.setActive(true);

        if (request.managerId() != null) {
            AppUser manager = userRepository.findById(request.managerId())
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Manager not found"));
            if (manager.getRole() != UserRole.MANAGER) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "managerId must reference a MANAGER user");
            }
            user.setManager(manager);
        }

        return UserSummaryResponse.from(userRepository.save(user));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
