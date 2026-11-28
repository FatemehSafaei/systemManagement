package org.example.systemmanagement.repository;

import org.example.systemmanagement.domain.AppNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AppNotificationRepository extends JpaRepository<AppNotification, Long> {

    List<AppNotification> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndReadFlagFalse(Long userId);

    @Query("""
            select n from AppNotification n
            where n.id = :id and n.user.id = :userId
            """)
    Optional<AppNotification> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);
}
