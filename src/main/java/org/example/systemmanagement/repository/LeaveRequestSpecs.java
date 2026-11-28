package org.example.systemmanagement.repository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.example.systemmanagement.domain.LeaveRequest;
import org.example.systemmanagement.domain.LeaveStatus;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class LeaveRequestSpecs {

    private LeaveRequestSpecs() {
    }

    public static Specification<LeaveRequest> forReport(
            LocalDate fromDate,
            LocalDate toDate,
            LeaveStatus status,
            Long employeeId,
            String department,
            Long managerId
    ) {
        return (root, query, cb) -> {
            Join<?, ?> employee = root.join("employee", JoinType.INNER);
            List<Predicate> predicates = new ArrayList<>();

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("toDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("fromDate"), toDate));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (employeeId != null) {
                predicates.add(cb.equal(employee.get("id"), employeeId));
            }
            if (department != null && !department.isBlank()) {
                predicates.add(cb.equal(employee.get("department"), department.trim()));
            }
            if (managerId != null) {
                predicates.add(cb.equal(employee.get("manager").get("id"), managerId));
            }

            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(cb.desc(root.get("createdAt")));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
