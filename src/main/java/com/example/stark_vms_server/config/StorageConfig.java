package com.example.stark_vms_server.config;

import com.example.stark_vms_server.service.document.DocumentFileValidator;
import com.example.stark_vms_server.storage.DocumentStorage;
import com.example.stark_vms_server.storage.SupabaseStorageAdapter;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
        prefix = "app.storage", name = "provider",
        havingValue = "supabase", matchIfMissing = true
)
@EnableConfigurationProperties(StorageProperties.class)
public class StorageConfig {

    @Bean
    public RestClient supabaseStorageClient(
            StorageProperties properties
    ) {
        Duration timeout = Duration.ofSeconds(
                properties.timeoutSeconds()
        );

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();

        JdkClientHttpRequestFactory requestFactory =
                new JdkClientHttpRequestFactory(httpClient);

        requestFactory.setReadTimeout(timeout);

        return RestClient.builder()
                .baseUrl(properties.baseUrl().toString())
                .defaultHeader("apikey", properties.secretKey())
                .requestFactory(requestFactory)
                .build();
    }
    @Bean
    public DocumentStorage documentStorage(
            @Qualifier("supabaseStorageClient") RestClient client,
            StorageProperties properties,
            DocumentFileValidator validator
    ) {
        return new SupabaseStorageAdapter(client, properties, validator);
    }
}