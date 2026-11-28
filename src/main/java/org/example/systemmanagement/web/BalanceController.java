package org.example.systemmanagement.web;

import org.example.systemmanagement.security.UserPrincipal;
import org.example.systemmanagement.service.LeaveService;
import org.example.systemmanagement.web.dto.BalanceSummaryResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/balances")
public class BalanceController {

    private final LeaveService leaveService;

    public BalanceController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public BalanceSummaryResponse myBalance(@AuthenticationPrincipal UserPrincipal principal) {
        return leaveService.balanceSummary(principal.getId());
    }
}