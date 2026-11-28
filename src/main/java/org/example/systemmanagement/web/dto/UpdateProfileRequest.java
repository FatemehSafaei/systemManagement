package org.example.systemmanagement.web.dto;

import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(max = 32) String theme,
        @Size(max = 32) String avatarKey,
        @Size(max = 16) String avatarColor
) {
}
