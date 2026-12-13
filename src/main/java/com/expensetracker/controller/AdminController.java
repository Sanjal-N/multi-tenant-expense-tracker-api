package com.expensetracker.controller;

import com.expensetracker.service.SubscriptionAlertService;
import com.expensetracker.service.SubscriptionAlertService.RenewalCheckResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operational endpoints restricted to users with the ADMIN role (403 for everyone else).
 * The ADMIN role is never granted through the public API; promote a user directly in the database.
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Operational endpoints (ADMIN role only)")
public class AdminController {

    private final SubscriptionAlertService subscriptionAlertService;

    @PostMapping("/jobs/renewal-check")
    @Operation(summary = "Trigger the subscription renewal job immediately (across all tenants)")
    public RenewalCheckResult triggerRenewalCheck() {
        return subscriptionAlertService.processRenewals();
    }
}
