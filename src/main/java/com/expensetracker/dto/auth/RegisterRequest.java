package com.expensetracker.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @Schema(example = "Jane Doe")
        @NotBlank @Size(max = 120) String fullName,

        @Schema(example = "jane@example.com")
        @NotBlank @Email @Size(max = 255) String email,

        @Schema(example = "Str0ngPassw0rd!")
        @NotBlank @Size(min = 8, max = 100, message = "must be between 8 and 100 characters") String password
) {
}
