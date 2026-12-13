package com.expensetracker.scheduler;

import com.expensetracker.service.SubscriptionAlertService;
import com.expensetracker.service.SubscriptionAlertService.RenewalCheckResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionRenewalSchedulerTest {

    @Mock
    private SubscriptionAlertService alertService;

    @InjectMocks
    private SubscriptionRenewalScheduler scheduler;

    @Test
    void scheduledRunDelegatesToAlertService() {
        when(alertService.processRenewals()).thenReturn(new RenewalCheckResult(LocalDate.of(2026, 12, 13), 0, 2));

        scheduler.checkUpcomingRenewals();

        verify(alertService, times(1)).processRenewals();
    }

    @Test
    void failuresAreContainedSoTheSchedulerKeepsRunning() {
        when(alertService.processRenewals()).thenThrow(new RuntimeException("db down"));

        assertThatNoException().isThrownBy(scheduler::checkUpcomingRenewals);
        assertThat(scheduler.run("test")).isNull();
    }

    @Test
    void jobIsScheduledWithConfigurableCron() throws NoSuchMethodException {
        Scheduled scheduled = SubscriptionRenewalScheduler.class
                .getMethod("checkUpcomingRenewals").getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.cron()).isEqualTo("${app.scheduler.renewal-cron}");
    }
}
