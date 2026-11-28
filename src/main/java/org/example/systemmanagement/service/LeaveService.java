package org.example.systemmanagement.service;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.LeaveAuditAction;
import org.example.systemmanagement.domain.LeaveAuditEvent;
import org.example.systemmanagement.domain.LeaveRequest;
import org.example.systemmanagement.domain.LeaveStatus;
import org.example.systemmanagement.domain.LeaveType;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.exception.ApiException;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.repository.LeaveAuditEventRepository;
import org.example.systemmanagement.repository.LeaveRequestRepository;
import org.example.systemmanagement.web.dto.BalanceSummaryResponse;
import org.example.systemmanagement.web.dto.LeaveAuditEventResponse;
import org.example.systemmanagement.web.dto.LeaveRequestResponse;
import org.example.systemmanagement.web.dto.SubmitLeaveRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
public class LeaveService {

    private static final Set<LeaveStatus> ACTIVE_STATUSES = EnumSet.of(
            LeaveStatus.PENDING_MANAGER,
            LeaveStatus.PENDING_HR,
            LeaveStatus.APPROVED
    );

    private static final Set<LeaveStatus> PENDING_STATUSES = EnumSet.of(
            LeaveStatus.PENDING_MANAGER,
            LeaveStatus.PENDING_HR
    );

    private final LeaveRequestRepository leaveRequestRepository;
    private final AppUserRepository userRepository;
    private final LeaveAuditEventRepository auditEventRepository;
    private final WorkingDaysCalculator workingDaysCalculator;

    public LeaveService(
            LeaveRequestRepository leaveRequestRepository,
            AppUserRepository userRepository,
            LeaveAuditEventRepository auditEventRepository,
            WorkingDaysCalculator workingDaysCalculator
    ) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.userRepository = userRepository;
        this.auditEventRepository = auditEventRepository;
        this.workingDaysCalculator = workingDaysCalculator;
    }

    @Transactional(readOnly = true)
    public BalanceSummaryResponse balanceSummary(Long employeeId) {
        AppUser employee = requireUser(employeeId);
        List<LeaveRequest> all = leaveRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId);

        int pendingReserved = all.stream()
                .filter(r -> PENDING_STATUSES.contains(r.getStatus()))
                .filter(r -> affectsAnnualBalance(r.getLeaveType()))
                .mapToInt(this::safeDuration)
                .sum();

        int usedApproved = all.stream()
                .filter(r -> r.getStatus() == LeaveStatus.APPROVED)
                .filter(r -> affectsAnnualBalance(r.getLeaveType()))
                .mapToInt(this::safeDuration)
                .sum();

        long pendingCount = all.stream()
                .filter(r -> PENDING_STATUSES.contains(r.getStatus()))
                .count();

        int available = employee.getAnnualBalance() - pendingReserved;
        return new BalanceSummaryResponse(
                employee.getAnnualBalance(),
                pendingReserved,
                Math.max(available, 0),
                usedApproved,
                (int) pendingCount
        );
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> myRequests(Long employeeId) {
        return leaveRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LeaveRequestResponse getById(Long requestId, AppUser actor) {
        LeaveRequest request = requireRequest(requestId);
        assertCanView(request, actor);
        return toResponse(request);
    }

    @Transactional(readOnly = true)
    public List<LeaveAuditEventResponse> auditTrail(Long requestId, AppUser actor) {
        LeaveRequest request = requireRequest(requestId);
        assertCanView(request, actor);
        return auditEventRepository.findByLeaveRequestIdOrderByCreatedAtAsc(requestId).stream()
                .map(LeaveAuditEventResponse::from)
                .toList();
    }

    @Transactional
    public LeaveRequestResponse submit(Long employeeId, SubmitLeaveRequest dto) {
        AppUser employee = requireUser(employeeId);
        validateDates(dto);

        if (employee.getManager() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Employee has no manager assigned");
        }

        if (leaveRequestRepository.existsOverlapping(employeeId, ACTIVE_STATUSES, dto.fromDate(), dto.toDate())) {
            throw new ApiException(HttpStatus.CONFLICT, "Request overlaps an existing leave request");
        }

        int days = workingDaysCalculator.calculateChargeableDays(dto.leaveType(), dto.fromDate(), dto.toDate());
        if (affectsAnnualBalance(dto.leaveType())) {
            int reserved = pendingReservedDays(employeeId);
            int available = employee.getAnnualBalance() - reserved;
            if (available < days) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "Insufficient available balance. Available=" + available + ", requested=" + days
                );
            }
        }

        LeaveRequest request = new LeaveRequest();
        request.setEmployee(employee);
        request.setLeaveType(dto.leaveType());
        request.setFromDate(dto.fromDate());
        request.setToDate(dto.toDate());
        request.setFromTime(dto.fromTime());
        request.setToTime(dto.toTime());
        request.setReason(dto.reason());
        request.setStatus(LeaveStatus.PENDING_MANAGER);
        request = leaveRequestRepository.save(request);

        recordAudit(request, employee, LeaveAuditAction.SUBMITTED, null, LeaveStatus.PENDING_MANAGER,
                "Reserved " + days + " working day(s)");
        return toResponse(request);
    }

    @Transactional
    public LeaveRequestResponse cancel(Long requestId, Long employeeId) {
        LeaveRequest request = requireRequest(requestId);
        if (!request.getEmployee().getId().equals(employeeId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not allowed to cancel this request");
        }
        if (!PENDING_STATUSES.contains(request.getStatus())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only pending requests can be cancelled");
        }
        LeaveStatus from = request.getStatus();
        request.setStatus(LeaveStatus.CANCELLED);
        leaveRequestRepository.save(request);
        recordAudit(request, request.getEmployee(), LeaveAuditAction.CANCELLED, from, LeaveStatus.CANCELLED,
                "Reservation released");
        return toResponse(request);
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> pendingForManager(Long managerId) {
        return leaveRequestRepository.findPendingForManager(managerId, LeaveStatus.PENDING_MANAGER).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> pendingForHr() {
        return leaveRequestRepository.findByStatus(LeaveStatus.PENDING_HR).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> teamOverlapsForRequest(Long managerId, Long requestId) {
        LeaveRequest request = requireRequest(requestId);
        assertManagerOwnsRequest(request, requireUser(managerId));
        return leaveRequestRepository.findTeamOverlaps(
                        managerId,
                        ACTIVE_STATUSES,
                        request.getFromDate(),
                        request.getToDate()
                ).stream()
                .filter(r -> !r.getId().equals(requestId))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public LeaveRequestResponse approveByManager(Long requestId, Long managerId, String note) {
        LeaveRequest request = requireRequest(requestId);
        AppUser manager = requireUser(managerId);
        assertManagerOwnsRequest(request, manager);
        if (request.getStatus() != LeaveStatus.PENDING_MANAGER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Request is not pending manager approval");
        }

        LeaveStatus from = request.getStatus();
        if (request.getLeaveType() == LeaveType.SICK || request.getLeaveType() == LeaveType.UNPAID) {
            request.setStatus(LeaveStatus.PENDING_HR);
            request.setDecisionNote(note);
            request.setDecidedBy(manager);
            request.setDecidedAt(LocalDateTime.now());
            leaveRequestRepository.save(request);
            recordAudit(request, manager, LeaveAuditAction.MANAGER_APPROVED, from, LeaveStatus.PENDING_HR, note);
            return toResponse(request);
        }
        return finalizeApproved(request, manager, note, LeaveAuditAction.MANAGER_APPROVED, from);
    }

    @Transactional
    public LeaveRequestResponse rejectByManager(Long requestId, Long managerId, String note) {
        LeaveRequest request = requireRequest(requestId);
        AppUser manager = requireUser(managerId);
        assertManagerOwnsRequest(request, manager);
        if (request.getStatus() != LeaveStatus.PENDING_MANAGER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Request is not pending manager approval");
        }
        requireRejectionReason(note);

        LeaveStatus from = request.getStatus();
        request.setStatus(LeaveStatus.REJECTED);
        request.setDecidedBy(manager);
        request.setDecisionNote(note.trim());
        request.setDecidedAt(LocalDateTime.now());
        leaveRequestRepository.save(request);
        recordAudit(request, manager, LeaveAuditAction.MANAGER_REJECTED, from, LeaveStatus.REJECTED, note.trim());
        return toResponse(request);
    }

    @Transactional
    public LeaveRequestResponse approveByHr(Long requestId, Long hrUserId, String note) {
        LeaveRequest request = requireRequest(requestId);
        AppUser hr = requireUser(hrUserId);
        if (hr.getRole() != UserRole.HR) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only HR can approve this step");
        }
        if (request.getStatus() != LeaveStatus.PENDING_HR) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Request is not in HR queue");
        }
        return finalizeApproved(request, hr, note, LeaveAuditAction.HR_APPROVED, LeaveStatus.PENDING_HR);
    }

    @Transactional
    public LeaveRequestResponse rejectByHr(Long requestId, Long hrUserId, String note) {
        LeaveRequest request = requireRequest(requestId);
        AppUser hr = requireUser(hrUserId);
        if (hr.getRole() != UserRole.HR) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only HR can reject this step");
        }
        if (request.getStatus() != LeaveStatus.PENDING_HR) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Request is not in HR queue");
        }
        requireRejectionReason(note);

        LeaveStatus from = request.getStatus();
        request.setStatus(LeaveStatus.REJECTED);
        request.setDecidedBy(hr);
        request.setDecisionNote(note.trim());
        request.setDecidedAt(LocalDateTime.now());
        leaveRequestRepository.save(request);
        recordAudit(request, hr, LeaveAuditAction.HR_REJECTED, from, LeaveStatus.REJECTED, note.trim());
        return toResponse(request);
    }

    private LeaveRequestResponse finalizeApproved(
            LeaveRequest request,
            AppUser decidedBy,
            String note,
            LeaveAuditAction action,
            LeaveStatus from
    ) {
        AppUser employee = request.getEmployee();
        int days = workingDaysCalculator.calculateChargeableDays(
                request.getLeaveType(), request.getFromDate(), request.getToDate());

        if (affectsAnnualBalance(request.getLeaveType())) {
            // Reservation already held against available; deduct from stored remaining balance.
            if (employee.getAnnualBalance() < days) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Insufficient annual leave balance");
            }
            employee.setAnnualBalance(employee.getAnnualBalance() - days);
            userRepository.save(employee);
        }

        request.setStatus(LeaveStatus.APPROVED);
        request.setDecidedBy(decidedBy);
        request.setDecidedAt(LocalDateTime.now());
        if (note != null && !note.isBlank()) {
            request.setDecisionNote(note.trim());
        }
        leaveRequestRepository.save(request);
        String auditComment = (note == null || note.isBlank())
                ? "Approved; deducted " + days + " working day(s)"
                : note.trim() + " | deducted " + days + " working day(s)";
        recordAudit(request, decidedBy, action, from, LeaveStatus.APPROVED, auditComment);
        return toResponse(request);
    }

    private int pendingReservedDays(Long employeeId) {
        return leaveRequestRepository.findByEmployeeIdAndStatusIn(employeeId, PENDING_STATUSES).stream()
                .filter(r -> affectsAnnualBalance(r.getLeaveType()))
                .mapToInt(this::safeDuration)
                .sum();
    }

    private int safeDuration(LeaveRequest request) {
        try {
            return workingDaysCalculator.calculateChargeableDays(
                    request.getLeaveType(), request.getFromDate(), request.getToDate());
        } catch (ApiException ex) {
            return 0;
        }
    }

    private LeaveRequestResponse toResponse(LeaveRequest request) {
        return LeaveRequestResponse.from(request, safeDuration(request));
    }

    private void recordAudit(
            LeaveRequest request,
            AppUser actor,
            LeaveAuditAction action,
            LeaveStatus from,
            LeaveStatus to,
            String comment
    ) {
        LeaveAuditEvent event = new LeaveAuditEvent();
        event.setLeaveRequest(request);
        event.setActor(actor);
        event.setAction(action);
        event.setFromStatus(from);
        event.setToStatus(to);
        event.setComment(comment);
        event.setCreatedAt(LocalDateTime.now());
        auditEventRepository.save(event);
    }

    private void requireRejectionReason(String note) {
        if (note == null || note.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Rejection reason is required");
        }
    }

    private void assertManagerOwnsRequest(LeaveRequest request, AppUser manager) {
        if (manager.getRole() != UserRole.MANAGER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only a manager can decide at this step");
        }
        AppUser employeeManager = request.getEmployee().getManager();
        if (employeeManager == null || !employeeManager.getId().equals(manager.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Request is outside your team");
        }
    }

    private void assertCanView(LeaveRequest request, AppUser actor) {
        if (request.getEmployee().getId().equals(actor.getId())) {
            return;
        }
        if (actor.getRole() == UserRole.HR || actor.getRole() == UserRole.ADMIN) {
            return;
        }
        AppUser manager = request.getEmployee().getManager();
        if (manager != null && manager.getId().equals(actor.getId()) && actor.getRole() == UserRole.MANAGER) {
            return;
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "Not allowed to view this request");
    }

    private LeaveRequest requireRequest(Long id) {
        return leaveRequestRepository.findByIdWithEmployee(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Leave request not found"));
    }

    private AppUser requireUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private void validateDates(SubmitLeaveRequest dto) {
        if (dto.toDate().isBefore(dto.fromDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "End date must be on or after start date");
        }
        if (dto.leaveType() == LeaveType.HOURLY) {
            if (dto.fromTime() == null || dto.toTime() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Hourly leave requires fromTime and toTime");
            }
            if (!dto.toTime().isAfter(dto.fromTime())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "toTime must be after fromTime");
            }
        }
    }

    private boolean affectsAnnualBalance(LeaveType type) {
        return type == LeaveType.ANNUAL || type == LeaveType.HALF_DAY || type == LeaveType.HOURLY;
    }
}
