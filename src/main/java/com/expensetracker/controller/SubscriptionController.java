package com.expensetracker.controller;

import com.expensetracker.dto.common.PageResponse;
import com.expensetracker.dto.subscription.SubscriptionRequest;
import com.expensetracker.dto.subscription.SubscriptionResponse;
import com.expensetracker.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/subscriptions")
@RequiredArgsConstructor
@Tag(name = "Subscriptions", description = "Recurring subscriptions with renewal alerts")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @GetMapping
    @Operation(summary = "List subscriptions (paginated), optionally filtered by active status")
    public PageResponse<SubscriptionResponse> findAll(
            @Parameter(description = "Filter by active status") @RequestParam(required = false) Boolean active,
            @ParameterObject @PageableDefault(size = 20, sort = "nextBillingDate") Pageable pageable) {
        return subscriptionService.findAll(active, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a subscription by id")
    public SubscriptionResponse findById(@PathVariable Long id) {
        return subscriptionService.findById(id);
    }

    @PostMapping
    @Operation(summary = "Create a subscription")
    public ResponseEntity<SubscriptionResponse> create(@Valid @RequestBody SubscriptionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(subscriptionService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a subscription")
    public SubscriptionResponse update(@PathVariable Long id, @Valid @RequestBody SubscriptionRequest request) {
        return subscriptionService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a subscription")
    public void delete(@PathVariable Long id) {
        subscriptionService.delete(id);
    }
}
