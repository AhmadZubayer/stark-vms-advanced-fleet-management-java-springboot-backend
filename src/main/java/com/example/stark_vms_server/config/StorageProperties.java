package com.example.stark_vms_server.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        @NotNull URI baseUrl,
        @NotBlank String secretKey,
        @NotBlank String bucket,
        @Min(1) @Max(60) int timeoutSeconds
) {

    @AssertTrue(message = "Storage base URL must use HTTPS and have a hostname.")
    public boolean isSecureBaseUrl() {
        return baseUrl != null
                && "https".equalsIgnoreCase(baseUrl.getScheme())
                && baseUrl.getHost() != null;
    }
}