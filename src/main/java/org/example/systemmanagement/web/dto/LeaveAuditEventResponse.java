package org.example.systemmanagement.web.dto;

import org.example.systemmanagement.domain.LeaveAuditAction;
import org.example.systemmanagement.domain.LeaveAuditEvent;
import org.example.systemmanagement.domain.LeaveStatus;

import java.time.LocalDateTime;

public record LeaveAuditEventResponse(
        Long id,
        LeaveAuditAction action,
        LeaveStatus fromStatus,
        LeaveStatus toStatus,
        Long actorId,
        String actorName,
        String comment,
        LocalDateTime createdAt
) {
    public static LeaveAuditEventResponse from(LeaveAuditEvent event) {
        return new LeaveAuditEventResponse(
                event.getId(),
                event.getAction(),
                event.getFromStatus(),
                event.getToStatus(),
                event.getActor() != null ? event.getActor().getId() : null,
                event.getActor() != null ? event.getActor().getFullName() : null,
                event.getComment(),
                event.getCreatedAt()
        );
    }
}
