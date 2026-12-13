package com.expensetracker.integration;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies that one tenant can never read, modify or reference another tenant's data.
 */
class TenantIsolationIntegrationTest extends AbstractIntegrationTest {

    @Test
    void usersCannotAccessEachOthersExpenses() throws Exception {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();

        long aliceCategory = categoryId(alice, "Food & Dining");
        long aliceExpense = createExpense(alice, aliceCategory, "25.00", "2026-01-15");

        // Bob cannot read, update or delete Alice's expense -> 404 (existence not leaked)
        mockMvc.perform(authed(get("/api/v1/expenses/" + aliceExpense), bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(put("/api/v1/expenses/" + aliceExpense), bob)
                        .content(json(Map.of("amount", "1.00", "expenseDate", "2026-01-15",
                                "categoryId", categoryId(bob, "Food & Dining")))))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(delete("/api/v1/expenses/" + aliceExpense), bob))
                .andExpect(status().isNotFound());

        // Bob's listing does not include Alice's data
        mockMvc.perform(authed(get("/api/v1/expenses"), bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // Alice still sees her expense untouched
        mockMvc.perform(authed(get("/api/v1/expenses/" + aliceExpense), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(25.00));
    }

    @Test
    void usersCannotUseOrModifyEachOthersCategories() throws Exception {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();
        long aliceCategory = categoryId(alice, "Utilities");

        mockMvc.perform(authed(post("/api/v1/expenses"), bob)
                        .content(json(Map.of("amount", "10.00", "expenseDate", "2026-01-10", "categoryId", aliceCategory))))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(get("/api/v1/categories/" + aliceCategory), bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(delete("/api/v1/categories/" + aliceCategory), bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(post("/api/v1/budgets"), bob)
                        .content(json(Map.of("categoryId", aliceCategory, "month", "2026-01", "limitAmount", "100"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void usersCannotAccessEachOthersSubscriptions() throws Exception {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();

        String nextBilling = LocalDate.now(ZoneOffset.UTC).plusDays(20).toString();
        long subscriptionId = read(mockMvc.perform(authed(post("/api/v1/subscriptions"), alice)
                        .content(json(Map.of("name", "Netflix", "amount", "15.49", "billingCycle", "MONTHLY",
                                "nextBillingDate", nextBilling))))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();

        mockMvc.perform(authed(get("/api/v1/subscriptions/" + subscriptionId), bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(delete("/api/v1/subscriptions/" + subscriptionId), bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(get("/api/v1/subscriptions"), bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }
}
