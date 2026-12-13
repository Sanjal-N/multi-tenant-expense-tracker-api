package com.expensetracker.dto.subscription;

import com.expensetracker.entity.BillingCycle;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SubscriptionRequest(
        @Schema(example = "Netflix")
        @NotBlank @Size(max = 120) String name,

        @Schema(example = "15.49")
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,

        @Schema(example = "MONTHLY")
        @NotNull BillingCycle billingCycle,

        @Schema(example = "2026-12-15")
        @NotNull LocalDate nextBillingDate,

        @Schema(example = "true", description = "Defaults to true when omitted")
        Boolean active
) {
}
