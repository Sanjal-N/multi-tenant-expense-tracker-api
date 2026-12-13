package com.expensetracker.dto.budget;

import com.expensetracker.entity.Budget;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.YearMonth;

public record BudgetResponse(
        Long id,
        Long categoryId,
        String categoryName,
        @Schema(type = "string", example = "2026-12") YearMonth month,
        BigDecimal limitAmount
) {
    public static BudgetResponse from(Budget b) {
        return new BudgetResponse(b.getId(), b.getCategory().getId(), b.getCategory().getName(),
                YearMonth.from(b.getBudgetMonth()), b.getLimitAmount());
    }
}
