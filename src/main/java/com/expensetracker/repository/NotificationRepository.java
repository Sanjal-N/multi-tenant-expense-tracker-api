package com.expensetracker.repository;

import com.expensetracker.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @EntityGraph(attributePaths = "subscription")
    Page<Notification> findAllByUserId(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "subscription")
    Page<Notification> findAllByUserIdAndRead(Long userId, boolean read, Pageable pageable);

    @EntityGraph(attributePaths = "subscription")
    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndReadFalse(Long userId);

    boolean existsBySubscriptionIdAndDueDate(Long subscriptionId, LocalDate dueDate);

    @Modifying
    @Query("update Notification n set n.read = true where n.user.id = :userId and n.read = false")
    int markAllAsRead(@Param("userId") Long userId);
}
