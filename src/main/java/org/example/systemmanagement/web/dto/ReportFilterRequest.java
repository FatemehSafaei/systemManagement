package org.example.systemmanagement.web.dto;

import org.example.systemmanagement.domain.LeaveStatus;

import java.time.LocalDate;

public record ReportFilterRequest(
        LocalDate fromDate,
        LocalDate toDate,
        String department,
        Long employeeId,
        LeaveStatus status
) {
}
