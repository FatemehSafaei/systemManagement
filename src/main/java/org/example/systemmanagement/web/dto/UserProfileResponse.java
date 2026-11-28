package org.example.systemmanagement.web.dto;

public record UserProfileResponse(
        Long id,
        String username,
        String fullName,
        String role,
        int annualBalance,
        String department,
        String email,
        String theme,
        String avatarKey,
        String avatarColor
) {}
