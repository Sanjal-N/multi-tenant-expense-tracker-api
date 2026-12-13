package com.expensetracker.dto.expense;

import com.expensetracker.entity.Expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ExpenseResponse(
        Long id,
        BigDecimal amount,
        String description,
        LocalDate expenseDate,
        Long categoryId,
        String categoryName,
        boolean hasReceipt,
        String receiptFilename,
        String receiptContentType,
        Instant createdAt,
        Instant updatedAt
) {
    public static ExpenseResponse from(Expense e) {
        return new ExpenseResponse(
                e.getId(),
                e.getAmount(),
                e.getDescription(),
                e.getExpenseDate(),
                e.getCategory().getId(),
                e.getCategory().getName(),
                e.getReceiptKey() != null,
                e.getReceiptFilename(),
                e.getReceiptContentType(),
                e.getCreatedAt(),
                e.getUpdatedAt());
    }
}
