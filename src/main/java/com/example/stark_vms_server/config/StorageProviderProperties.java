package com.example.stark_vms_server.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProviderProperties(
        @DefaultValue("SUPABASE") Provider provider
) {
    public enum Provider {
        SUPABASE
    }
}
