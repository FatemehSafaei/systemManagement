package org.example.systemmanagement.web.dto;

import org.example.systemmanagement.domain.LeaveRequest;
import org.example.systemmanagement.domain.LeaveStatus;
import org.example.systemmanagement.domain.LeaveType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record LeaveRequestResponse(
        Long id,
        Long employeeId,
        String employeeName,
        String department,
        LeaveType leaveType,
        LocalDate fromDate,
        LocalDate toDate,
        LocalTime fromTime,
        LocalTime toTime,
        String reason,
        LeaveStatus status,
        int durationDays,
        LocalDateTime createdAt,
        Long decidedById,
        String decidedByName,
        String decisionNote,
        LocalDateTime decidedAt
) {
    public static LeaveRequestResponse from(LeaveRequest request, int durationDays) {
        return new LeaveRequestResponse(
                request.getId(),
                request.getEmployee().getId(),
                request.getEmployee().getFullName(),
                request.getEmployee().getDepartment(),
                request.getLeaveType(),
                request.getFromDate(),
                request.getToDate(),
                request.getFromTime(),
                request.getToTime(),
                request.getReason(),
                request.getStatus(),
                durationDays,
                request.getCreatedAt(),
                request.getDecidedBy() != null ? request.getDecidedBy().getId() : null,
                request.getDecidedBy() != null ? request.getDecidedBy().getFullName() : null,
                request.getDecisionNote(),
                request.getDecidedAt()
        );
    }
}
