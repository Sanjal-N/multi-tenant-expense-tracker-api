package com.expensetracker.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.aws.s3")
public record AwsS3Properties(
        boolean enabled,
        @NotBlank String bucket,
        @NotBlank String region,
        String endpoint,
        String accessKey,
        String secretKey,
        boolean pathStyleAccess
) {
}
