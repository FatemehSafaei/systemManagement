package org.example.systemmanagement.web;

import org.example.systemmanagement.domain.LeaveStatus;
import org.example.systemmanagement.security.UserPrincipal;
import org.example.systemmanagement.service.ReportService;
import org.example.systemmanagement.web.dto.LeaveRequestResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/leave-requests")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR', 'ADMIN')")
    public List<LeaveRequestResponse> search(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) LeaveStatus status
    ) {
        return reportService.search(principal.getId(), fromDate, toDate, department, employeeId, status);
    }

    @GetMapping("/leave-requests/export")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR', 'ADMIN')")
    public ResponseEntity<byte[]> export(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) LeaveStatus status
    ) {
        byte[] csv = reportService.exportCsv(principal.getId(), fromDate, toDate, department, employeeId, status);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"leave-report.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv);
    }

    @GetMapping("/employees")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR', 'ADMIN')")
    public List<Map<String, Object>> employees(@AuthenticationPrincipal UserPrincipal principal) {
        return reportService.employeesForFilter(principal.getId()).stream()
                .map(u -> Map.<String, Object>of(
                        "id", u.getId(),
                        "fullName", u.getFullName(),
                        "username", u.getUsername(),
                        "department", u.getDepartment() == null ? "" : u.getDepartment()
                ))
                .toList();
    }

    @GetMapping("/departments")
    @PreAuthorize("hasAnyRole('MANAGER', 'HR', 'ADMIN')")
    public List<String> departments(@AuthenticationPrincipal UserPrincipal principal) {
        return reportService.departmentsForFilter(principal.getId());
    }
}
