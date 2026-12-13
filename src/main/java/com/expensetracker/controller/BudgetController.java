package com.expensetracker.controller;

import com.expensetracker.dto.budget.BudgetRequest;
import com.expensetracker.dto.budget.BudgetResponse;
import com.expensetracker.dto.budget.BudgetSummaryResponse;
import com.expensetracker.service.BudgetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/v1/budgets")
@RequiredArgsConstructor
@Tag(name = "Budgets", description = "Monthly budget limits per category")
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping
    @Operation(summary = "List budgets, optionally for a single month")
    public List<BudgetResponse> findAll(
            @Parameter(description = "Month in yyyy-MM format", example = "2026-12")
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return budgetService.findAll(month);
    }

    @GetMapping("/summary")
    @Operation(summary = "Total spent, remaining budget and percentage used for a month (defaults to current month)")
    public BudgetSummaryResponse summary(
            @Parameter(description = "Month in yyyy-MM format", example = "2026-12")
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth month) {
        return budgetService.getSummary(month);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a budget by id")
    public BudgetResponse findById(@PathVariable Long id) {
        return budgetService.findById(id);
    }

    @PostMapping
    @Operation(summary = "Create a monthly budget for a category")
    public ResponseEntity<BudgetResponse> create(@Valid @RequestBody BudgetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(budgetService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a budget")
    public BudgetResponse update(@PathVariable Long id, @Valid @RequestBody BudgetRequest request) {
        return budgetService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a budget")
    public void delete(@PathVariable Long id) {
        budgetService.delete(id);
    }
}
