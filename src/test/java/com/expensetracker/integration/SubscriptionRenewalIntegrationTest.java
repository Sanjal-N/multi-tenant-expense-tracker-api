package com.expensetracker.integration;

import com.expensetracker.service.SubscriptionAlertService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end test of the renewal job: subscriptions -> scheduler logic -> notifications endpoint.
 */
class SubscriptionRenewalIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private SubscriptionAlertService subscriptionAlertService;

    @Test
    void renewalJobCreatesAlertsOnlyForActiveSubscriptionsDueWithinThreeDays() throws Exception {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        createSubscription(alice, "Netflix", today.plusDays(2), true);     // due soon -> alert
        createSubscription(alice, "Spotify", today.plusDays(10), true);    // outside window
        createSubscription(alice, "Old Gym", today.plusDays(1), false);    // inactive
        createSubscription(bob, "AWS", today.plusDays(3), true);           // Bob's own alert

        subscriptionAlertService.processRenewals();
        subscriptionAlertService.processRenewals(); // idempotent: second run creates no duplicates

        mockMvc.perform(authed(get("/api/v1/notifications"), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("SUBSCRIPTION_RENEWAL"))
                .andExpect(jsonPath("$.content[0].subscriptionName").value("Netflix"))
                .andExpect(jsonPath("$.content[0].dueDate").value(today.plusDays(2).toString()))
                .andExpect(jsonPath("$.content[0].message", containsString("in 2 days")))
                .andExpect(jsonPath("$.content[0].read").value(false));

        mockMvc.perform(authed(get("/api/v1/notifications"), bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].subscriptionName").value("AWS"));
    }

    @Test
    void notificationsCanBeMarkedAsReadOnlyByOwner() throws Exception {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();
        createSubscription(alice, "GitHub Copilot", LocalDate.now(ZoneOffset.UTC).plusDays(1), true);
        subscriptionAlertService.processRenewals();

        JsonNode page = read(mockMvc.perform(authed(get("/api/v1/notifications"), alice))
                .andExpect(status().isOk()).andReturn());
        long notificationId = page.get("content").get(0).get("id").asLong();

        mockMvc.perform(authed(get("/api/v1/notifications/unread-count"), alice))
                .andExpect(jsonPath("$.unread").value(1));
        mockMvc.perform(authed(patch("/api/v1/notifications/" + notificationId + "/read"), bob))
                .andExpect(status().isNotFound());
        mockMvc.perform(authed(patch("/api/v1/notifications/" + notificationId + "/read"), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
        mockMvc.perform(authed(get("/api/v1/notifications"), alice).param("unreadOnly", "true"))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void subscriptionCrudAndValidation() throws Exception {
        String token = registerAndGetToken();
        long id = createSubscription(token, "Vercel Pro", LocalDate.now(ZoneOffset.UTC).plusDays(30), true);

        mockMvc.perform(authed(put("/api/v1/subscriptions/" + id), token)
                        .content(json(Map.of("name", "Vercel Pro", "amount", "240.00", "billingCycle", "YEARLY",
                                "nextBillingDate", "2027-06-01", "active", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.billingCycle").value("YEARLY"))
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(authed(get("/api/v1/subscriptions"), token).param("active", "true"))
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(authed(post("/api/v1/subscriptions"), token)
                        .content("{\"name\":\"Bad\",\"amount\":5,\"billingCycle\":\"WEEKLY\",\"nextBillingDate\":\"2027-01-01\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(authed(delete("/api/v1/subscriptions/" + id), token)).andExpect(status().isNoContent());
        mockMvc.perform(authed(get("/api/v1/subscriptions/" + id), token)).andExpect(status().isNotFound());
    }

    private long createSubscription(String token, String name, LocalDate next, boolean active) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("amount", "9.99");
        body.put("billingCycle", "MONTHLY");
        body.put("nextBillingDate", next.toString());
        body.put("active", active);
        return read(mockMvc.perform(authed(post("/api/v1/subscriptions"), token).content(json(body)))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }
}
