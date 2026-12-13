package com.expensetracker.repository;

import com.expensetracker.entity.Subscription;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    Page<Subscription> findAllByUserId(Long userId, Pageable pageable);

    Page<Subscription> findAllByUserIdAndActive(Long userId, boolean active, Pageable pageable);

    Optional<Subscription> findByIdAndUserId(Long id, Long userId);

    /** Active subscriptions (across all tenants) whose next billing date falls within [from, to]. Used by the scheduler. */
    @EntityGraph(attributePaths = "user")
    List<Subscription> findAllByActiveTrueAndNextBillingDateBetween(LocalDate from, LocalDate to);

    /** Active subscriptions whose billing date has already passed and must be rolled forward. */
    List<Subscription> findAllByActiveTrueAndNextBillingDateBefore(LocalDate date);
}
