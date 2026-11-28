package org.example.systemmanagement.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SelfRegisterRequest(
        @NotBlank @Size(max = 64) String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 120) String fullName,
        @Email @Size(max = 120) String email,
        @NotBlank
        @Size(max = 10)
        @Pattern(regexp = "^\\d{10}$", message = "National ID must be 10 digits")
        String nationalId,
        @Size(max = 100) String department,
        @NotNull Long managerId
) {
}
