package org.example.systemmanagement.service;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.LeaveRequest;
import org.example.systemmanagement.domain.LeaveStatus;
import org.example.systemmanagement.domain.LeaveType;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.exception.ApiException;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.repository.LeaveRequestRepository;
import org.example.systemmanagement.web.dto.LeaveRequestResponse;
import org.example.systemmanagement.web.dto.SubmitLeaveRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class LeaveService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final AppUserRepository userRepository;

    public LeaveService(LeaveRequestRepository leaveRequestRepository, AppUserRepository userRepository) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> myRequests(Long employeeId) {
        return leaveRequestRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
                .map(LeaveRequestResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public LeaveRequestResponse getById(Long requestId, AppUser actor) {
        LeaveRequest request = requireRequest(requestId);
        assertCanView(request, actor);
        return LeaveRequestResponse.from(request);
    }

    @Transactional
    public LeaveRequestResponse submit(Long employeeId, SubmitLeaveRequest dto) {
        AppUser employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        validateDates(dto);
        int days = calculateDeductDays(dto.leaveType(), dto.fromDate(), dto.toDate());
        if (affectsAnnualBalance(dto.leaveType()) && employee.getAnnualBalance() < days) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Insufficient annual leave balance");
        }
        if (employee.getManager() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Employee has no manager assigned");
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
        return LeaveRequestResponse.from(leaveRequestRepository.save(request));
    }

    @Transactional
    public LeaveRequestResponse cancel(Long requestId, Long employeeId) {
        LeaveRequest request = requireRequest(requestId);
        if (!request.getEmployee().getId().equals(employeeId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not allowed to cancel this request");
        }
        if (request.getStatus() != LeaveStatus.PENDING_MANAGER && request.getStatus() != LeaveStatus.PENDING_HR) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only pending requests can be cancelled");
        }
        request.setStatus(LeaveStatus.CANCELLED);
        return LeaveRequestResponse.from(leaveRequestRepository.save(request));
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> pendingForManager(Long managerId) {
        return leaveRequestRepository.findPendingForManager(managerId, LeaveStatus.PENDING_MANAGER).stream()
                .map(LeaveRequestResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> pendingForHr() {
        return leaveRequestRepository.findByStatus(LeaveStatus.PENDING_HR).stream()
                .map(LeaveRequestResponse::from)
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
        if (request.getLeaveType() == LeaveType.SICK || request.getLeaveType() == LeaveType.UNPAID) {
            request.setStatus(LeaveStatus.PENDING_HR);
            request.setDecisionNote(note);
            request.setDecidedBy(manager);
            return LeaveRequestResponse.from(leaveRequestRepository.save(request));
        }
        return finalizeApproved(request, manager, note);
    }

    @Transactional
    public LeaveRequestResponse rejectByManager(Long requestId, Long managerId, String note) {
        LeaveRequest request = requireRequest(requestId);
        AppUser manager = requireUser(managerId);
        assertManagerOwnsRequest(request, manager);
        if (request.getStatus() != LeaveStatus.PENDING_MANAGER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Request is not pending manager approval");
        }
        if (note == null || note.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Rejection reason is required");
        }
        request.setStatus(LeaveStatus.REJECTED);
        request.setDecidedBy(manager);
        request.setDecisionNote(note.trim());
        return LeaveRequestResponse.from(leaveRequestRepository.save(request));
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
        return finalizeApproved(request, hr, note);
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
        if (note == null || note.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Rejection reason is required");
        }
        request.setStatus(LeaveStatus.REJECTED);
        request.setDecidedBy(hr);
        request.setDecisionNote(note.trim());
        return LeaveRequestResponse.from(leaveRequestRepository.save(request));
    }

    private LeaveRequestResponse finalizeApproved(LeaveRequest request, AppUser decidedBy, String note) {
        AppUser employee = request.getEmployee();
        int days = calculateDeductDays(request.getLeaveType(), request.getFromDate(), request.getToDate());
        if (affectsAnnualBalance(request.getLeaveType())) {
            if (employee.getAnnualBalance() < days) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Insufficient annual leave balance");
            }
            employee.setAnnualBalance(employee.getAnnualBalance() - days);
            userRepository.save(employee);
        }
        request.setStatus(LeaveStatus.APPROVED);
        request.setDecidedBy(decidedBy);
        if (note != null && !note.isBlank()) {
            request.setDecisionNote(note.trim());
        }
        return LeaveRequestResponse.from(leaveRequestRepository.save(request));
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
            throw new ApiException(HttpStatus.BAD_REQUEST, "End date cannot be before start date");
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

    private int calculateDeductDays(LeaveType type, java.time.LocalDate from, java.time.LocalDate to) {
        return switch (type) {
            case ANNUAL -> (int) ChronoUnit.DAYS.between(from, to) + 1;
            case HALF_DAY -> 1;
            case HOURLY, SICK, UNPAID -> 0;
        };
    }
}
