package org.example.systemmanagement.web.dto;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.UserRole;

public record UserSummaryResponse(
        Long id,
        String username,
        String fullName,
        UserRole role,
        String department,
        String jobTitle,
        String email,
        String nationalId,
        Long managerId,
        String managerName,
        int annualBalance,
        boolean active
) {
    public static UserSummaryResponse from(AppUser user) {
        return new UserSummaryResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole(),
                user.getDepartment(),
                user.getJobTitle(),
                user.getEmail(),
                user.getNationalId(),
                user.getManager() != null ? user.getManager().getId() : null,
                user.getManager() != null ? user.getManager().getFullName() : null,
                user.getAnnualBalance(),
                user.isActive()
        );
    }
}
