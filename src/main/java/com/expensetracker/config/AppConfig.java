package com.expensetracker.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class AppConfig {

    /** Injectable clock so time-dependent logic (budgets, scheduler) is deterministic in tests. */
    @Bean
    public Clock clock(SchedulerProperties schedulerProperties) {
        return Clock.system(ZoneId.of(schedulerProperties.zone()));
    }

    /** Scheduling can be disabled with SCHEDULER_ENABLED=false (e.g. in tests or extra replicas). */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(prefix = "app.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
    static class SchedulingConfig {
    }
}
