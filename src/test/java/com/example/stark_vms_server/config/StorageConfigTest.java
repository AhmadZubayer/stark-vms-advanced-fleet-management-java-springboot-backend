package com.example.stark_vms_server.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.stark_vms_server.service.document.DocumentFileValidator;
import com.example.stark_vms_server.storage.DocumentStorage;
import com.example.stark_vms_server.storage.SupabaseStorageAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class StorageConfigTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(StorageConfig.class, ProviderBinding.class)
            .withBean(DocumentFileValidator.class)
            .withPropertyValues(
                    "app.storage.base-url=https://storage.example.test",
                    "app.storage.secret-key=test-secret-value",
                    "app.storage.bucket=vehicle-documents",
                    "app.storage.timeout-seconds=15"
            );

    @Test
    void defaultsToSupabaseWithoutChangingExistingConfiguration() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(DocumentStorage.class);
            assertThat(context.getBean(DocumentStorage.class))
                    .isInstanceOf(SupabaseStorageAdapter.class);
            assertThat(context.getBean(StorageProviderProperties.class).provider())
                    .isEqualTo(StorageProviderProperties.Provider.SUPABASE);
        });
    }

    @Test
    void selectsSupabaseWhenConfiguredExplicitly() {
        contextRunner.withPropertyValues("app.storage.provider=supabase")
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(DocumentStorage.class);
                    assertThat(context.getBean(DocumentStorage.class))
                            .isInstanceOf(SupabaseStorageAdapter.class);
                });
    }

    @Test
    void rejectsUnsupportedProvidersAtStartup() {
        contextRunner.withPropertyValues("app.storage.provider=unknown")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void validatesSupabaseConfigurationAtStartup() {
        contextRunner.withPropertyValues("app.storage.base-url=http://storage.example.test")
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(StorageProviderProperties.class)
    static class ProviderBinding {
    }
}
