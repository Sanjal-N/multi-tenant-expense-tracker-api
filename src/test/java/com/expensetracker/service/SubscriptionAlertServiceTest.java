package com.expensetracker.service;

import com.expensetracker.config.SchedulerProperties;
import com.expensetracker.entity.*;
import com.expensetracker.repository.NotificationRepository;
import com.expensetracker.repository.SubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionAlertServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    @Mock
    private SubscriptionRepository subscriptionRepository;
    @Mock
    private NotificationRepository notificationRepository;

    private SubscriptionAlertService service;
    private final User user = User.builder().id(1L).email("jane@example.com").build();

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-13T08:00:00Z"), ZoneOffset.UTC);
        SchedulerProperties props = new SchedulerProperties(true, "0 0 8 * * *", 3, "UTC");
        service = new SubscriptionAlertService(subscriptionRepository, notificationRepository, props, clock);
    }

    @Test
    void createsAlertForSubscriptionDueWithinThreeDays() {
        Subscription netflix = subscription(5L, "Netflix", TODAY.plusDays(2), BillingCycle.MONTHLY);
        when(subscriptionRepository.findAllByActiveTrueAndNextBillingDateBetween(TODAY, TODAY.plusDays(3)))
                .thenReturn(List.of(netflix));
        when(notificationRepository.existsBySubscriptionIdAndDueDate(5L, TODAY.plusDays(2))).thenReturn(false);

        int created = service.createUpcomingRenewalAlerts(TODAY);

        assertThat(created).isEqualTo(1);
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        Notification n = captor.getValue();
        assertThat(n.getUser()).isSameAs(user);
        assertThat(n.getSubscription()).isSameAs(netflix);
        assertThat(n.getType()).isEqualTo(NotificationType.SUBSCRIPTION_RENEWAL);
        assertThat(n.getDueDate()).isEqualTo(TODAY.plusDays(2));
        assertThat(n.getMessage()).contains("Netflix").contains("in 2 days").contains("2026-12-15");
        assertThat(n.isRead()).isFalse();
    }

    @Test
    void doesNotDuplicateAlertForSameBillingDate() {
        Subscription netflix = subscription(5L, "Netflix", TODAY.plusDays(1), BillingCycle.MONTHLY);
        when(subscriptionRepository.findAllByActiveTrueAndNextBillingDateBetween(TODAY, TODAY.plusDays(3)))
                .thenReturn(List.of(netflix));
        when(notificationRepository.existsBySubscriptionIdAndDueDate(5L, TODAY.plusDays(1))).thenReturn(true);

        int created = service.createUpcomingRenewalAlerts(TODAY);

        assertThat(created).isZero();
        verify(notificationRepository, never()).save(any());
    }

    @Test
    void queriesOnlyTheConfiguredWindow() {
        when(subscriptionRepository.findAllByActiveTrueAndNextBillingDateBetween(TODAY, TODAY.plusDays(3)))
                .thenReturn(List.of());

        assertThat(service.createUpcomingRenewalAlerts(TODAY)).isZero();
        verify(subscriptionRepository).findAllByActiveTrueAndNextBillingDateBetween(TODAY, TODAY.plusDays(3));
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void advancesOverdueMonthlyAndYearlyBillingDates() {
        Subscription monthly = subscription(1L, "Spotify", LocalDate.of(2026, 10, 20), BillingCycle.MONTHLY);
        Subscription yearly = subscription(2L, "Domain", LocalDate.of(2025, 6, 1), BillingCycle.YEARLY);
        when(subscriptionRepository.findAllByActiveTrueAndNextBillingDateBefore(TODAY))
                .thenReturn(List.of(monthly, yearly));

        int advanced = service.advanceOverdueBillingDates(TODAY);

        assertThat(advanced).isEqualTo(2);
        assertThat(monthly.getNextBillingDate()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(yearly.getNextBillingDate()).isEqualTo(LocalDate.of(2027, 6, 1));
        verify(subscriptionRepository).saveAll(List.of(monthly, yearly));
    }

    @Test
    void processRenewalsUsesClockDateAndAlertsRolledForwardSubscriptions() {
        // Billing date 2026-11-14 is overdue -> rolled to 2026-12-14 -> inside 3-day window -> alert created
        Subscription gym = subscription(9L, "Gym", LocalDate.of(2026, 11, 14), BillingCycle.MONTHLY);
        when(subscriptionRepository.findAllByActiveTrueAndNextBillingDateBefore(TODAY)).thenReturn(List.of(gym));
        when(subscriptionRepository.findAllByActiveTrueAndNextBillingDateBetween(TODAY, TODAY.plusDays(3)))
                .thenAnswer(inv -> List.of(gym));
        when(notificationRepository.existsBySubscriptionIdAndDueDate(9L, LocalDate.of(2026, 12, 14))).thenReturn(false);

        SubscriptionAlertService.RenewalCheckResult result = service.processRenewals();

        assertThat(result.runDate()).isEqualTo(TODAY);
        assertThat(result.billingDatesAdvanced()).isEqualTo(1);
        assertThat(result.alertsCreated()).isEqualTo(1);
        assertThat(gym.getNextBillingDate()).isEqualTo(LocalDate.of(2026, 12, 14));
    }

    @Test
    void messageUsesFriendlyRelativeWording() {
        assertThat(SubscriptionAlertService.buildMessage(subscription(1L, "A", TODAY, BillingCycle.MONTHLY), TODAY))
                .contains("renews today");
        assertThat(SubscriptionAlertService.buildMessage(subscription(1L, "A", TODAY.plusDays(1), BillingCycle.YEARLY), TODAY))
                .contains("renews tomorrow").contains("YEARLY");
    }

    private Subscription subscription(Long id, String name, LocalDate next, BillingCycle cycle) {
        return Subscription.builder()
                .id(id).user(user).name(name).amount(new BigDecimal("9.99"))
                .billingCycle(cycle).nextBillingDate(next).active(true)
                .build();
    }
}
