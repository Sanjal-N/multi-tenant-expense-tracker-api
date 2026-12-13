package com.expensetracker.service;

import com.expensetracker.config.SchedulerProperties;
import com.expensetracker.entity.Notification;
import com.expensetracker.entity.NotificationType;
import com.expensetracker.entity.Subscription;
import com.expensetracker.repository.NotificationRepository;
import com.expensetracker.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Core logic behind the daily renewal job. Kept separate from the scheduler so it can be
 * unit-tested with a fixed {@link Clock} and invoked manually.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionAlertService {

    private final SubscriptionRepository subscriptionRepository;
    private final NotificationRepository notificationRepository;
    private final SchedulerProperties schedulerProperties;
    private final Clock clock;

    public record RenewalCheckResult(LocalDate runDate, int billingDatesAdvanced, int alertsCreated) {
    }

    @Transactional
    public RenewalCheckResult processRenewals() {
        LocalDate today = LocalDate.now(clock);
        int advanced = advanceOverdueBillingDates(today);
        int created = createUpcomingRenewalAlerts(today);
        return new RenewalCheckResult(today, advanced, created);
    }

    /**
     * Rolls forward the next billing date of active subscriptions whose date has already passed,
     * so they keep generating alerts for future cycles.
     */
    @Transactional
    public int advanceOverdueBillingDates(LocalDate today) {
        List<Subscription> overdue = subscriptionRepository.findAllByActiveTrueAndNextBillingDateBefore(today);
        for (Subscription s : overdue) {
            LocalDate next = s.getNextBillingDate();
            while (next.isBefore(today)) {
                next = s.getBillingCycle().next(next);
            }
            s.setNextBillingDate(next);
        }
        if (!overdue.isEmpty()) {
            subscriptionRepository.saveAll(overdue);
        }
        return overdue.size();
    }

    /**
     * Creates one {@link NotificationType#SUBSCRIPTION_RENEWAL} notification for every active
     * subscription billed within the next {@code alertDaysAhead} days. Idempotent: a subscription
     * never receives two alerts for the same billing date.
     */
    @Transactional
    public int createUpcomingRenewalAlerts(LocalDate today) {
        LocalDate windowEnd = today.plusDays(schedulerProperties.alertDaysAhead());
        List<Subscription> dueSoon = subscriptionRepository
                .findAllByActiveTrueAndNextBillingDateBetween(today, windowEnd);

        int created = 0;
        for (Subscription s : dueSoon) {
            if (notificationRepository.existsBySubscriptionIdAndDueDate(s.getId(), s.getNextBillingDate())) {
                continue;
            }
            notificationRepository.save(Notification.builder()
                    .user(s.getUser())
                    .subscription(s)
                    .type(NotificationType.SUBSCRIPTION_RENEWAL)
                    .dueDate(s.getNextBillingDate())
                    .message(buildMessage(s, today))
                    .build());
            created++;
        }
        return created;
    }

    static String buildMessage(Subscription s, LocalDate today) {
        long days = ChronoUnit.DAYS.between(today, s.getNextBillingDate());
        String when = days == 0 ? "today" : days == 1 ? "tomorrow" : "in " + days + " days";
        return "Your %s subscription (%s) of %s renews %s on %s."
                .formatted(s.getName(), s.getBillingCycle(), s.getAmount().toPlainString(), when,
                        s.getNextBillingDate());
    }
}
