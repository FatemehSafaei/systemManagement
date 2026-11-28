package org.example.systemmanagement.web.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(max = 32) String theme,
        @Size(max = 32) String avatarKey,
        @Size(max = 16) String avatarColor,
        @Size(max = 120) String fullName,
        @Size(max = 120)
        @Pattern(
                regexp = "^$|^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$",
                message = "must be a well-formed email address"
        )
        String email,
        @Size(max = 10)
        @Pattern(regexp = "^$|^\\d{10}$", message = "National ID must be 10 digits")
        String nationalId,
        @Size(max = 100) String jobTitle
) {
}
