package org.example.systemmanagement.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminResetPasswordRequest(
        @NotNull Long userId,
        @NotBlank @Size(min = 8, max = 72) String newPassword
) {
}
