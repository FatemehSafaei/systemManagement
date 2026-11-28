package org.example.systemmanagement.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmResetPasswordRequest(
        @NotBlank @Size(max = 64) String token,
        @NotBlank @Size(min = 8, max = 72) String newPassword
) {
}
