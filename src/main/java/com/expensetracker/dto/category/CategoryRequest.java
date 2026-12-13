package com.expensetracker.dto.category;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @Schema(example = "Cloud Hosting")
        @NotBlank @Size(max = 80) String name,

        @Schema(example = "AWS, GCP and Vercel bills")
        @Size(max = 255) String description
) {
}
