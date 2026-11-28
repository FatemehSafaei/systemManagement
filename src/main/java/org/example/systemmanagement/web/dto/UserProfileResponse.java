package org.example.systemmanagement.web.dto;

public record UserProfileResponse(
        Long id,
        String username,
        String fullName,
        String role,
        int annualBalance,
        String department,
        String jobTitle,
        String email,
        String nationalId,
        String theme,
        String avatarKey,
        String avatarColor
) {}
