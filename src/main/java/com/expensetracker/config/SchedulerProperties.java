package com.expensetracker.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.scheduler")
public record SchedulerProperties(
        boolean enabled,
        @NotBlank String renewalCron,
        @Min(0) int alertDaysAhead,
        @NotBlank String zone
) {
}
