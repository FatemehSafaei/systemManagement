package org.example.systemmanagement.repository;

import org.example.systemmanagement.domain.LeaveAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface LeaveAuditEventRepository extends JpaRepository<LeaveAuditEvent, Long> {

    @Query("""
            select e from LeaveAuditEvent e
            left join fetch e.actor
            where e.leaveRequest.id = :leaveRequestId
            order by e.createdAt asc
            """)
    List<LeaveAuditEvent> findByLeaveRequestIdOrderByCreatedAtAsc(@Param("leaveRequestId") Long leaveRequestId);
}
