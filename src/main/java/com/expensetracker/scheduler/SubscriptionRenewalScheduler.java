package com.expensetracker.scheduler;

import com.expensetracker.service.SubscriptionAlertService;
import com.expensetracker.service.SubscriptionAlertService.RenewalCheckResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Daily background job that rolls forward past billing dates and creates renewal alerts for
 * subscriptions due within the configured window (default: 3 days).
 * <p>
 * Also runs once on startup so alerts are not missed after a redeploy. The job is idempotent.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SubscriptionRenewalScheduler {

    private final SubscriptionAlertService subscriptionAlertService;

    @Scheduled(cron = "${app.scheduler.renewal-cron}", zone = "${app.scheduler.zone}")
    public void checkUpcomingRenewals() {
        run("scheduled");
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        run("startup");
    }

    RenewalCheckResult run(String trigger) {
        try {
            RenewalCheckResult result = subscriptionAlertService.processRenewals();
            log.info("Subscription renewal check ({}) for {}: {} billing date(s) advanced, {} alert(s) created",
                    trigger, result.runDate(), result.billingDatesAdvanced(), result.alertsCreated());
            return result;
        } catch (Exception ex) {
            log.error("Subscription renewal check ({}) failed", trigger, ex);
            return null;
        }
    }
}
