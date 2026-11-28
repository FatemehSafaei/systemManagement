package org.example.systemmanagement.repository;

import org.example.systemmanagement.domain.LeaveRequest;
import org.example.systemmanagement.domain.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {

    List<LeaveRequest> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

    List<LeaveRequest> findByEmployeeIdAndStatusIn(Long employeeId, Collection<LeaveStatus> statuses);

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

    @Query("""
            select case when count(lr) > 0 then true else false end
            from LeaveRequest lr
            where lr.employee.id = :employeeId
              and lr.status in :statuses
              and lr.fromDate <= :toDate
              and lr.toDate >= :fromDate
            """)
    boolean existsOverlapping(
            @Param("employeeId") Long employeeId,
            @Param("statuses") Collection<LeaveStatus> statuses,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            select lr from LeaveRequest lr
            join fetch lr.employee e
            where e.manager.id = :managerId
              and lr.status in :statuses
              and lr.fromDate <= :toDate
              and lr.toDate >= :fromDate
            order by lr.fromDate asc
            """)
    List<LeaveRequest> findTeamOverlaps(
            @Param("managerId") Long managerId,
            @Param("statuses") Collection<LeaveStatus> statuses,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
            select lr from LeaveRequest lr
            join fetch lr.employee e
            where e.manager.id = :managerId
              and lr.status in :statuses
              and lr.fromDate <= :toDate
              and lr.toDate >= :fromDate
            order by lr.fromDate asc, e.fullName asc
            """)
    List<LeaveRequest> findTeamCalendar(
            @Param("managerId") Long managerId,
            @Param("statuses") Collection<LeaveStatus> statuses,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

}
