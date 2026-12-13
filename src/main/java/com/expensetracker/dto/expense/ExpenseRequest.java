package com.expensetracker.dto.expense;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseRequest(
        @Schema(example = "49.99")
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,

        @Schema(example = "Team lunch")
        @Size(max = 255) String description,

        @Schema(example = "2026-12-10")
        @NotNull @PastOrPresent LocalDate expenseDate,

        @Schema(example = "1")
        @NotNull Long categoryId
) {
}
