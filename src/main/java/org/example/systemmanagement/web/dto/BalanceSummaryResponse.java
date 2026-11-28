package org.example.systemmanagement.web.dto;

public record BalanceSummaryResponse(
        int annualBalance,
        int pendingReserved,
        int available,
        int usedApproved,
        int pendingRequestCount
) {
}
