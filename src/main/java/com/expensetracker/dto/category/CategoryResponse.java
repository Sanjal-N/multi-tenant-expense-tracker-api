package com.expensetracker.dto.category;

import com.expensetracker.entity.Category;

import java.time.Instant;

public record CategoryResponse(
        Long id,
        String name,
        String description,
        boolean defaultCategory,
        Instant createdAt
) {
    public static CategoryResponse from(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getDescription(), c.isDefaultCategory(), c.getCreatedAt());
    }
}
