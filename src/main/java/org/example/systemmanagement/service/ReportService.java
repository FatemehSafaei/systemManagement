package org.example.systemmanagement.service;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.LeaveRequest;
import org.example.systemmanagement.domain.LeaveStatus;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.exception.ApiException;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.repository.LeaveRequestRepository;
import org.example.systemmanagement.repository.LeaveRequestSpecs;
import org.example.systemmanagement.web.dto.LeaveRequestResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class ReportService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final AppUserRepository userRepository;
    private final WorkingDaysCalculator workingDaysCalculator;

    public ReportService(
            LeaveRequestRepository leaveRequestRepository,
            AppUserRepository userRepository,
            WorkingDaysCalculator workingDaysCalculator
    ) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.userRepository = userRepository;
        this.workingDaysCalculator = workingDaysCalculator;
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> search(
            Long actorId,
            LocalDate fromDate,
            LocalDate toDate,
            String department,
            Long employeeId,
            LeaveStatus status
    ) {
        AppUser actor = requireReporter(actorId);
        validateDateRange(fromDate, toDate);
        Long managerScope = resolveManagerScope(actor);
        assertEmployeeInScope(actor, managerScope, employeeId);

        return leaveRequestRepository.findAll(LeaveRequestSpecs.forReport(
                        fromDate,
                        toDate,
                        status,
                        employeeId,
                        blankToNull(department),
                        managerScope
                )).stream()
                .map(r -> LeaveRequestResponse.from(r, duration(r)))
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(
            Long actorId,
            LocalDate fromDate,
            LocalDate toDate,
            String department,
            Long employeeId,
            LeaveStatus status
    ) {
        List<LeaveRequestResponse> rows = search(actorId, fromDate, toDate, department, employeeId, status);
        StringBuilder csv = new StringBuilder();
        csv.append('\ufeff');
        csv.append("id,employeeId,employeeName,department,leaveType,fromDate,toDate,durationDays,status,reason,decidedBy,decisionNote,createdAt,decidedAt\n");
        for (LeaveRequestResponse row : rows) {
            csv.append(row.id()).append(',')
                    .append(row.employeeId()).append(',')
                    .append(csvEscape(row.employeeName())).append(',')
                    .append(csvEscape(row.department())).append(',')
                    .append(row.leaveType()).append(',')
                    .append(row.fromDate()).append(',')
                    .append(row.toDate()).append(',')
                    .append(row.durationDays()).append(',')
                    .append(row.status()).append(',')
                    .append(csvEscape(row.reason())).append(',')
                    .append(csvEscape(row.decidedByName())).append(',')
                    .append(csvEscape(row.decisionNote())).append(',')
                    .append(row.createdAt()).append(',')
                    .append(row.decidedAt() != null ? row.decidedAt() : "")
                    .append('\n');
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public List<AppUser> employeesForFilter(Long actorId) {
        AppUser actor = requireReporter(actorId);
        if (actor.getRole() == UserRole.MANAGER) {
            return userRepository.findByManagerIdAndRole(actor.getId(), UserRole.EMPLOYEE);
        }
        return userRepository.findByRole(UserRole.EMPLOYEE);
    }

    @Transactional(readOnly = true)
    public List<String> departmentsForFilter(Long actorId) {
        Set<String> departments = new LinkedHashSet<>();
        for (AppUser user : employeesForFilter(actorId)) {
            if (user.getDepartment() != null && !user.getDepartment().isBlank()) {
                departments.add(user.getDepartment().trim());
            }
        }
        return List.copyOf(departments);
    }

    private void assertEmployeeInScope(AppUser actor, Long managerScope, Long employeeId) {
        if (employeeId == null) {
            return;
        }
        AppUser target = userRepository.findById(employeeId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Employee not found for filter"));
        if (managerScope != null) {
            if (target.getManager() == null || !Objects.equals(target.getManager().getId(), managerScope)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Employee is outside your reporting scope");
            }
        } else if (actor.getRole() != UserRole.HR && actor.getRole() != UserRole.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Reports are only available to managers and HR");
        }
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Report toDate must be on or after fromDate");
        }
    }

    private AppUser requireReporter(Long actorId) {
        AppUser actor = requireUser(actorId);
        if (actor.getRole() != UserRole.MANAGER
                && actor.getRole() != UserRole.HR
                && actor.getRole() != UserRole.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Reports are only available to managers and HR");
        }
        return actor;
    }

    private Long resolveManagerScope(AppUser actor) {
        if (actor.getRole() == UserRole.MANAGER) {
            return actor.getId();
        }
        return null;
    }

    private int duration(LeaveRequest request) {
        try {
            return workingDaysCalculator.calculateChargeableDays(
                    request.getLeaveType(), request.getFromDate(), request.getToDate());
        } catch (ApiException ex) {
            return 0;
        }
    }

    private AppUser requireUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
