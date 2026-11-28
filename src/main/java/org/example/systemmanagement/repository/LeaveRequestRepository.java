package org.example.systemmanagement.repository;

import org.example.systemmanagement.domain.LeaveRequest;
import org.example.systemmanagement.domain.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    List<LeaveRequest> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

    @Query("""
            select lr from LeaveRequest lr
            join fetch lr.employee e
            left join fetch e.manager
            where e.manager.id = :managerId and lr.status = :status
            order by lr.createdAt desc
            """)
    List<LeaveRequest> findPendingForManager(@Param("managerId") Long managerId,
                                             @Param("status") LeaveStatus status);

    @Query("""
            select lr from LeaveRequest lr
            join fetch lr.employee e
            left join fetch e.manager
            where lr.status = :status
            order by lr.createdAt desc
            """)
    List<LeaveRequest> findByStatus(@Param("status") LeaveStatus status);

    @Query("""
            select lr from LeaveRequest lr
            join fetch lr.employee e
            left join fetch e.manager
            left join fetch lr.decidedBy
            where lr.id = :id
            """)
    Optional<LeaveRequest> findByIdWithEmployee(@Param("id") Long id);
}
