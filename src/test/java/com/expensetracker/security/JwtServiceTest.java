package com.expensetracker.security;

import com.expensetracker.config.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = Base64.getEncoder()
            .encodeToString("unit-test-secret-key-with-at-least-32-bytes!!".getBytes());
    private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");

    private JwtService jwtService;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(new JwtProperties(SECRET, 60_000, "test-issuer"), Clock.fixed(NOW, ZoneOffset.UTC));
        principal = new UserPrincipal(42L, "jane@example.com", "hash", "Jane", "USER");
    }

    @Test
    void generatedTokenIsValidAndCarriesSubject() {
        String token = jwtService.generateToken(principal);

        assertThat(jwtService.validateAndGetSubject(token)).contains("jane@example.com");
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtService.generateToken(principal);
        String tampered = token.substring(0, token.length() - 4) + "abcd";

        assertThat(jwtService.validateAndGetSubject(tampered)).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        String token = jwtService.generateToken(principal);
        JwtService later = new JwtService(new JwtProperties(SECRET, 60_000, "test-issuer"),
                Clock.fixed(NOW.plusSeconds(3600), ZoneOffset.UTC));

        assertThat(later.validateAndGetSubject(token)).isEmpty();
    }

    @Test
    void tokenSignedWithDifferentKeyIsRejected() {
        String otherSecret = Base64.getEncoder().encodeToString("another-secret-key-with-at-least-32-bytes!!".getBytes());
        JwtService other = new JwtService(new JwtProperties(otherSecret, 60_000, "test-issuer"),
                Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(jwtService.validateAndGetSubject(other.generateToken(principal))).isEmpty();
    }

    @Test
    void garbageTokenIsRejected() {
        assertThat(jwtService.validateAndGetSubject("not-a-jwt")).isEmpty();
    }

    @Test
    void shortSecretFailsFast() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes());
        assertThatThrownBy(() -> new JwtService(new JwtProperties(shortSecret, 60_000, "x"), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }
}
