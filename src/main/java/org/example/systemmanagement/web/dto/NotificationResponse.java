package org.example.systemmanagement.web.dto;

import org.example.systemmanagement.domain.AppNotification;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        String title,
        String message,
        boolean read,
        Long leaveRequestId,
        LocalDateTime createdAt
) {
    public static NotificationResponse from(AppNotification n) {
        return new NotificationResponse(
                n.getId(),
                n.getTitle(),
                n.getMessage(),
                n.isReadFlag(),
                n.getLeaveRequest() != null ? n.getLeaveRequest().getId() : null,
                n.getCreatedAt()
        );
    }
}
