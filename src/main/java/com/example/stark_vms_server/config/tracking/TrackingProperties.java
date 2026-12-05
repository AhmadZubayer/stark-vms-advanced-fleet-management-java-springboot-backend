package com.example.stark_vms_server.config.tracking;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tracking")
public record TrackingProperties(
        @DefaultValue("5") @Min(1) @Max(5) int maxVehicles,
        @DefaultValue("150") @Min(1) long onlineTimeoutSeconds
) {
}
