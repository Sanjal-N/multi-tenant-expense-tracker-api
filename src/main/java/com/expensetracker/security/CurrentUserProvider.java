package com.expensetracker.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resolves the authenticated tenant. Every service method uses this id to scope queries,
 * which is the core of the multi-tenant isolation guarantee.
 */
@Component
public class CurrentUserProvider {

    public UserPrincipal getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            throw new AuthenticationCredentialsNotFoundException("No authenticated user in context");
        }
        return principal;
    }

    public Long getCurrentUserId() {
        return getCurrentUser().getId();
    }
}
