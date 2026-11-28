package org.example.systemmanagement.web.dto;

public record LoginResponse(
        String accessToken,
        String tokenType,
        Long userId,
        String username,
        String fullName,
        String role,
        int annualBalance,
        String email,
        String department,
        String jobTitle,
        String nationalId,
        String theme,
        String avatarKey,
        String avatarColor
) {}
