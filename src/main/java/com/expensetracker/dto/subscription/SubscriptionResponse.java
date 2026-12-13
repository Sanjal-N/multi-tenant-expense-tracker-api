package com.expensetracker.dto.subscription;

import com.expensetracker.entity.BillingCycle;
import com.expensetracker.entity.Subscription;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record SubscriptionResponse(
        Long id,
        String name,
        BigDecimal amount,
        BillingCycle billingCycle,
        LocalDate nextBillingDate,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static SubscriptionResponse from(Subscription s) {
        return new SubscriptionResponse(s.getId(), s.getName(), s.getAmount(), s.getBillingCycle(),
                s.getNextBillingDate(), s.isActive(), s.getCreatedAt(), s.getUpdatedAt());
    }
}
