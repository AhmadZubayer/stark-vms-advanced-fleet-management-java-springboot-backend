package com.example.stark_vms_server.service.tracking;

import static com.example.stark_vms_server.exception.GlobalExceptionHandler.simulatorUnavailable;

import com.example.stark_vms_server.config.tracking.SimulatorProperties;
import java.time.Duration;
import java.util.List;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class SimulatorClient {

    private final RestClient client;

    public SimulatorClient(SimulatorProperties properties) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        client = RestClient.builder()
                .baseUrl(properties.url().toString())
                .defaultHeader("X-Sim-Key", properties.key())
                .requestFactory(factory)
                .build();
    }

    public void start(List<Long> trackerIds, int intervalSeconds) {
        post(client.post().uri("/simulation/start").body(new StartRequest(trackerIds, intervalSeconds)));
    }

    public void keepAlive() {
        post(client.post().uri("/simulation/keepalive"));
    }

    public void stop() {
        post(client.post().uri("/simulation/stop"));
    }

    private void post(RestClient.RequestHeadersSpec<?> request) {
        try {
            request.retrieve().toBodilessEntity();
        } catch (RestClientException exception) {
            throw simulatorUnavailable();
        }
    }

    private record StartRequest(List<Long> trackerIds, int intervalSeconds) {
    }
}
