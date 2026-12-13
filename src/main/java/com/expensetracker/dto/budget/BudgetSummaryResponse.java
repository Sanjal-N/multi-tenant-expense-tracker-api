package com.expensetracker.dto.budget;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Aggregated budget utilisation for a single month.
 */
public record BudgetSummaryResponse(
        @Schema(type = "string", example = "2026-12") YearMonth month,
        BigDecimal totalBudget,
        BigDecimal totalSpent,
        BigDecimal totalRemaining,
        BigDecimal percentageUsed,
        List<CategoryBudgetSummary> categories
) {
    public record CategoryBudgetSummary(
            Long budgetId,
            Long categoryId,
            String categoryName,
            BigDecimal limitAmount,
            BigDecimal spent,
            BigDecimal remaining,
            BigDecimal percentageUsed,
            boolean overBudget
    ) {
    }
}
