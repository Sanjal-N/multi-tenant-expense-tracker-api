package com.expensetracker.service;

import com.expensetracker.dto.common.PageResponse;
import com.expensetracker.dto.subscription.SubscriptionRequest;
import com.expensetracker.dto.subscription.SubscriptionResponse;
import com.expensetracker.entity.Subscription;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.repository.SubscriptionRepository;
import com.expensetracker.repository.UserRepository;
import com.expensetracker.security.CurrentUserProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;

    @Transactional(readOnly = true)
    public PageResponse<SubscriptionResponse> findAll(Boolean active, Pageable pageable) {
        Long userId = currentUserProvider.getCurrentUserId();
        Page<Subscription> page = active == null
                ? subscriptionRepository.findAllByUserId(userId, pageable)
                : subscriptionRepository.findAllByUserIdAndActive(userId, active, pageable);
        return PageResponse.from(page, SubscriptionResponse::from);
    }

    @Transactional(readOnly = true)
    public SubscriptionResponse findById(Long id) {
        return SubscriptionResponse.from(getOwnedSubscription(id, currentUserProvider.getCurrentUserId()));
    }

    @Transactional
    public SubscriptionResponse create(SubscriptionRequest request) {
        Long userId = currentUserProvider.getCurrentUserId();
        Subscription subscription = Subscription.builder()
                .user(userRepository.getReferenceById(userId))
                .name(request.name().trim())
                .amount(request.amount())
                .billingCycle(request.billingCycle())
                .nextBillingDate(request.nextBillingDate())
                .active(request.active() == null || request.active())
                .build();
        return SubscriptionResponse.from(subscriptionRepository.save(subscription));
    }

    @Transactional
    public SubscriptionResponse update(Long id, SubscriptionRequest request) {
        Subscription subscription = getOwnedSubscription(id, currentUserProvider.getCurrentUserId());
        subscription.setName(request.name().trim());
        subscription.setAmount(request.amount());
        subscription.setBillingCycle(request.billingCycle());
        subscription.setNextBillingDate(request.nextBillingDate());
        if (request.active() != null) {
            subscription.setActive(request.active());
        }
        return SubscriptionResponse.from(subscriptionRepository.saveAndFlush(subscription));
    }

    @Transactional
    public void delete(Long id) {
        subscriptionRepository.delete(getOwnedSubscription(id, currentUserProvider.getCurrentUserId()));
    }

    private Subscription getOwnedSubscription(Long id, Long userId) {
        return subscriptionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Subscription", id));
    }
}
