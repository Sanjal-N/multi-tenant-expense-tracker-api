package com.expensetracker.entity;

import java.time.LocalDate;

public enum BillingCycle {
    MONTHLY {
        @Override
        public LocalDate next(LocalDate from) {
            return from.plusMonths(1);
        }
    },
    YEARLY {
        @Override
        public LocalDate next(LocalDate from) {
            return from.plusYears(1);
        }
    };

    /** Returns the billing date that follows {@code from} for this cycle. */
    public abstract LocalDate next(LocalDate from);
}
