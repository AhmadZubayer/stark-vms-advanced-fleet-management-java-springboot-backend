package com.example.stark_vms_server.config.document;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.ocr")
public record OcrProperties(
        @NotBlank String executable,
        @NotBlank String languages,
        @Min(1) @Max(120) int timeoutSeconds
) {
}