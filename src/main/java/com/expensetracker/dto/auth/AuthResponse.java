package com.expensetracker.dto.auth;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInMs,
        Long userId,
        String email,
        String fullName
) {
    public static AuthResponse bearer(String token, long expiresInMs, Long userId, String email, String fullName) {
        return new AuthResponse(token, "Bearer", expiresInMs, userId, email, fullName);
    }
}
