package com.expensetracker.integration;

import com.expensetracker.entity.Role;
import com.expensetracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void registerReturnsJwtAndSeedsDefaultCategories() throws Exception {
        String email = uniqueEmail();

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Jane Doe", "email", email, "password", "Str0ngPassw0rd!"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken", not(emptyString())))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.email").value(email));

        String token = registerAndGetToken();
        mockMvc.perform(authed(get("/api/v1/categories"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[*].name", hasItems("Food & Dining", "Cloud Hosting", "Utilities")))
                .andExpect(jsonPath("$[0].defaultCategory").value(true));
    }

    @Test
    void passwordIsStoredAsBcryptHash() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email, "Str0ngPassw0rd!");

        String stored = userRepository.findByEmailIgnoreCase(email).orElseThrow().getPassword();
        org.assertj.core.api.Assertions.assertThat(stored).startsWith("$2").isNotEqualTo("Str0ngPassw0rd!");
    }

    @Test
    void duplicateRegistrationReturns409() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email, "Str0ngPassw0rd!");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "Jane", "email", email.toUpperCase(), "password", "Str0ngPassw0rd!"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void invalidRegistrationReturns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("fullName", "", "email", "not-an-email", "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.path").value("/api/v1/auth/register"));
    }

    @Test
    void loginWithValidCredentialsReturnsToken() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email, "Str0ngPassw0rd!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", "Str0ngPassw0rd!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", not(emptyString())));
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email, "Str0ngPassw0rd!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", "WrongPassword!"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/expenses"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/v1/expenses"));
    }

    @Test
    void protectedEndpointWithInvalidTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/expenses").header(HttpHeaders.AUTHORIZATION, "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminEndpointReturns403ForRegularUserAnd200ForAdmin() throws Exception {
        String email = uniqueEmail();
        String userToken = registerAndGetToken(email, "Str0ngPassw0rd!");

        mockMvc.perform(authed(post("/api/v1/admin/jobs/renewal-check"), userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        var user = userRepository.findByEmailIgnoreCase(email).orElseThrow();
        user.setRole(Role.ADMIN);
        userRepository.save(user);

        mockMvc.perform(authed(post("/api/v1/admin/jobs/renewal-check"), userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.runDate").exists());
    }

    @Test
    void unknownResourceReturns404() throws Exception {
        String token = registerAndGetToken();
        mockMvc.perform(authed(get("/api/v1/expenses/999999"), token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Expense not found with id 999999"));
    }

    @Test
    void openApiDocsArePublic() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Multi-Tenant Expense & Subscription Tracker API"));
    }

    @Test
    void frontendStaticAssetsArePublic() throws Exception {
        mockMvc.perform(get("/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/styles.css")).andExpect(status().isOk());
        mockMvc.perform(get("/app.js")).andExpect(status().isOk());
    }
}
