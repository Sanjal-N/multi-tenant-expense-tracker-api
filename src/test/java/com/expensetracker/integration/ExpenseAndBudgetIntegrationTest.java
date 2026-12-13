package com.expensetracker.integration;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExpenseAndBudgetIntegrationTest extends AbstractIntegrationTest {

    @Test
    void expensesCanBeFilteredByDateRangeAndCategoryWithPagination() throws Exception {
        String token = registerAndGetToken();
        long food = categoryId(token, "Food & Dining");
        long cloud = categoryId(token, "Cloud Hosting");

        createExpense(token, food, "10.00", "2026-03-01");
        createExpense(token, food, "20.00", "2026-03-15");
        createExpense(token, cloud, "30.00", "2026-03-20");
        createExpense(token, food, "40.00", "2026-04-02");

        // Date range only
        mockMvc.perform(authed(get("/api/v1/expenses"), token)
                        .param("from", "2026-03-01").param("to", "2026-03-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                // default sort: newest first
                .andExpect(jsonPath("$.content[0].expenseDate").value("2026-03-20"));

        // Date range + category
        mockMvc.perform(authed(get("/api/v1/expenses"), token)
                        .param("from", "2026-03-01").param("to", "2026-03-31").param("categoryId", String.valueOf(food)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].categoryName").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is("Food & Dining"))));

        // Pagination + custom sort
        mockMvc.perform(authed(get("/api/v1/expenses"), token)
                        .param("page", "1").param("size", "3").param("sort", "amount,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].amount").value(40.00));
    }

    @Test
    void invalidFilterInputsReturn400() throws Exception {
        String token = registerAndGetToken();

        mockMvc.perform(authed(get("/api/v1/expenses"), token)
                        .param("from", "2026-05-01").param("to", "2026-04-01"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(authed(get("/api/v1/expenses"), token).param("from", "not-a-date"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(authed(get("/api/v1/expenses"), token).param("sort", "doesNotExist"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(authed(post("/api/v1/expenses"), token)
                        .content(json(Map.of("amount", "-5", "expenseDate", "2026-01-01"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.amount").exists())
                .andExpect(jsonPath("$.fieldErrors.categoryId").exists());
    }

    @Test
    void expenseCanBeUpdatedAndDeleted() throws Exception {
        String token = registerAndGetToken();
        long food = categoryId(token, "Food & Dining");
        long id = createExpense(token, food, "12.50", "2026-02-01");

        mockMvc.perform(authed(put("/api/v1/expenses/" + id), token)
                        .content(json(Map.of("amount", "99.99", "description", "updated", "expenseDate", "2026-02-02",
                                "categoryId", categoryId(token, "Shopping")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(99.99))
                .andExpect(jsonPath("$.categoryName").value("Shopping"));

        mockMvc.perform(authed(delete("/api/v1/expenses/" + id), token)).andExpect(status().isNoContent());
        mockMvc.perform(authed(get("/api/v1/expenses/" + id), token)).andExpect(status().isNotFound());
    }

    @Test
    void categoryInUseCannotBeDeleted() throws Exception {
        String token = registerAndGetToken();
        long food = categoryId(token, "Food & Dining");
        createExpense(token, food, "5.00", "2026-02-01");

        mockMvc.perform(authed(delete("/api/v1/categories/" + food), token))
                .andExpect(status().isConflict());

        long custom = read(mockMvc.perform(authed(post("/api/v1/categories"), token)
                        .content(json(Map.of("name", "Side Project", "description", "Domains & APIs"))))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        mockMvc.perform(authed(delete("/api/v1/categories/" + custom), token))
                .andExpect(status().isNoContent());
    }

    @Test
    void budgetSummaryReportsSpentRemainingAndPercentage() throws Exception {
        String token = registerAndGetToken();
        long food = categoryId(token, "Food & Dining");
        long cloud = categoryId(token, "Cloud Hosting");

        mockMvc.perform(authed(post("/api/v1/budgets"), token)
                        .content(json(Map.of("categoryId", food, "month", "2026-06", "limitAmount", "400.00"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.month").value("2026-06"));
        mockMvc.perform(authed(post("/api/v1/budgets"), token)
                        .content(json(Map.of("categoryId", cloud, "month", "2026-06", "limitAmount", "100.00"))))
                .andExpect(status().isCreated());
        // Duplicate budget for same category/month -> 409
        mockMvc.perform(authed(post("/api/v1/budgets"), token)
                        .content(json(Map.of("categoryId", cloud, "month", "2026-06", "limitAmount", "50.00"))))
                .andExpect(status().isConflict());

        createExpense(token, food, "100.00", "2026-06-05");
        createExpense(token, food, "50.00", "2026-06-30");
        createExpense(token, cloud, "120.00", "2026-06-10");
        createExpense(token, food, "999.00", "2026-07-01"); // outside month

        mockMvc.perform(authed(get("/api/v1/budgets/summary"), token).param("month", "2026-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2026-06"))
                .andExpect(jsonPath("$.totalBudget").value(500.00))
                .andExpect(jsonPath("$.totalSpent").value(270.00))
                .andExpect(jsonPath("$.totalRemaining").value(230.00))
                .andExpect(jsonPath("$.percentageUsed").value(54.00))
                .andExpect(jsonPath("$.categories", hasSize(2)))
                .andExpect(jsonPath("$.categories[0].categoryName").value("Cloud Hosting"))
                .andExpect(jsonPath("$.categories[0].percentageUsed").value(120.00))
                .andExpect(jsonPath("$.categories[0].overBudget").value(true))
                .andExpect(jsonPath("$.categories[1].categoryName").value("Food & Dining"))
                .andExpect(jsonPath("$.categories[1].spent").value(150.00))
                .andExpect(jsonPath("$.categories[1].remaining").value(250.00))
                .andExpect(jsonPath("$.categories[1].percentageUsed").value(37.50));
    }
}
