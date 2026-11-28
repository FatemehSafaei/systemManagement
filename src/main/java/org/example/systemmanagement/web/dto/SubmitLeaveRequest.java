package org.example.systemmanagement.web.dto;

import jakarta.validation.constraints.NotNull;
import org.example.systemmanagement.domain.LeaveType;

import java.time.LocalDate;
import java.time.LocalTime;

public record SubmitLeaveRequest(
        @NotNull LeaveType leaveType,
        @NotNull LocalDate fromDate,
        @NotNull LocalDate toDate,
        LocalTime fromTime,
        LocalTime toTime,
        String reason
) {}
