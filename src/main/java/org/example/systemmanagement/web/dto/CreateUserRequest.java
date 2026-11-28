package org.example.systemmanagement.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.example.systemmanagement.domain.UserRole;

public record CreateUserRequest(
        @NotBlank @Size(max = 64) String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 120) String fullName,
        @Size(max = 10) String nationalId,
        @NotNull UserRole role,
        @Size(max = 100) String department,
        @Size(max = 100) String jobTitle,
        @Size(max = 120) String email,
        Long managerId,
        @Min(0) Integer annualBalance
) {
}
