package com.expensetracker.dto.budget;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.YearMonth;

public record BudgetRequest(
        @Schema(example = "1")
        @NotNull Long categoryId,

        @Schema(type = "string", example = "2026-12", description = "Budget month in yyyy-MM format")
        @NotNull YearMonth month,

        @Schema(example = "500.00")
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal limitAmount
) {
}
