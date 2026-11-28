package org.example.systemmanagement.web;

import jakarta.validation.Valid;
import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.security.UserPrincipal;
import org.example.systemmanagement.service.LeaveService;
import org.example.systemmanagement.web.dto.DecisionRequest;
import org.example.systemmanagement.web.dto.LeaveAuditEventResponse;
import org.example.systemmanagement.web.dto.LeaveRequestResponse;
import org.example.systemmanagement.web.dto.SubmitLeaveRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/leave-requests")
public class LeaveRequestController {

    private final LeaveService leaveService;
    private final AppUserRepository userRepository;

    public LeaveRequestController(LeaveService leaveService, AppUserRepository userRepository) {
        this.leaveService = leaveService;
        this.userRepository = userRepository;
    }

    @PostMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    public LeaveRequestResponse submit(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SubmitLeaveRequest request
    ) {
        return leaveService.submit(principal.getId(), request);
    }

    @GetMapping("/mine")
    public List<LeaveRequestResponse> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return leaveService.myRequests(principal.getId());
    }

    @GetMapping("/pending/manager")
    @PreAuthorize("hasRole('MANAGER')")
    public List<LeaveRequestResponse> pendingManager(@AuthenticationPrincipal UserPrincipal principal) {
        return leaveService.pendingForManager(principal.getId());
    }

    @GetMapping("/pending/hr")
    @PreAuthorize("hasRole('HR')")
    public List<LeaveRequestResponse> pendingHr() {
        return leaveService.pendingForHr();
    }

    @GetMapping("/team-calendar")
    @PreAuthorize("hasRole('MANAGER')")
    public List<LeaveRequestResponse> teamCalendar(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return leaveService.teamCalendar(principal.getId(), from, to);
    }

    @GetMapping("/{id}")
    public LeaveRequestResponse get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return leaveService.getById(id, requireUser(principal.getId()));
    }

    @GetMapping("/{id}/audit")
    public List<LeaveAuditEventResponse> audit(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        return leaveService.auditTrail(id, requireUser(principal.getId()));
    }

    @GetMapping("/{id}/team-overlaps")
    @PreAuthorize("hasRole('MANAGER')")
    public List<LeaveRequestResponse> teamOverlaps(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id
    ) {
        return leaveService.teamOverlapsForRequest(principal.getId(), id);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public LeaveRequestResponse cancel(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return leaveService.cancel(id, principal.getId());
    }

    @PostMapping("/{id}/manager/approve")
    @PreAuthorize("hasRole('MANAGER')")
    public LeaveRequestResponse managerApprove(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) DecisionRequest body
    ) {
        return leaveService.approveByManager(id, principal.getId(), body != null ? body.comment() : null);
    }

    @PostMapping("/{id}/manager/reject")
    @PreAuthorize("hasRole('MANAGER')")
    public LeaveRequestResponse managerReject(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) DecisionRequest body
    ) {
        return leaveService.rejectByManager(id, principal.getId(), body != null ? body.comment() : null);
    }

    @PostMapping("/{id}/manager/request-info")
    @PreAuthorize("hasRole('MANAGER')")
    public LeaveRequestResponse requestInfo(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) DecisionRequest body
    ) {
        return leaveService.requestMoreInfo(id, principal.getId(), body != null ? body.comment() : null);
    }

    @PostMapping("/{id}/provide-info")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public LeaveRequestResponse provideInfo(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) DecisionRequest body
    ) {
        return leaveService.provideMoreInfo(id, principal.getId(), body != null ? body.comment() : null);
    }

    @PostMapping("/{id}/hr/approve")
    @PreAuthorize("hasRole('HR')")
    public LeaveRequestResponse hrApprove(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) DecisionRequest body
    ) {
        return leaveService.approveByHr(id, principal.getId(), body != null ? body.comment() : null);
    }

    @PostMapping("/{id}/hr/reject")
    @PreAuthorize("hasRole('HR')")
    public LeaveRequestResponse hrReject(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @RequestBody(required = false) DecisionRequest body
    ) {
        return leaveService.rejectByHr(id, principal.getId(), body != null ? body.comment() : null);
    }

    private AppUser requireUser(Long id) {
        return userRepository.findById(id).orElseThrow();
    }
}