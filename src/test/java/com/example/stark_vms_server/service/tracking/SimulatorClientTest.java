package com.example.stark_vms_server.service.tracking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.stark_vms_server.config.tracking.SimulatorProperties;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

class SimulatorClientTest {

    @Test
    void usesSharedKeyAndSendsOnlyTrackerIds() throws Exception {
        var requests = new ConcurrentLinkedQueue<Received>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/simulation/", exchange -> {
            try (exchange) {
                requests.add(new Received(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                        exchange.getRequestHeaders().getFirst("X-Sim-Key"),
                        new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
                exchange.sendResponseHeaders(
                        exchange.getRequestURI().getPath().endsWith("/stop") ? 503 : 204, -1);
            }
        });
        server.start();
        try {
            var address = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            var client = new SimulatorClient(new SimulatorProperties(address, "test-only-key"));
            client.start(List.of(2L, 5L), 60);
            client.keepAlive();
            assertThatThrownBy(client::stop).isInstanceOfSatisfying(ResponseStatusException.class,
                    exception -> assertThat(exception.getStatusCode().value()).isEqualTo(503));
        } finally {
            server.stop(0);
        }

        assertThat(requests).allSatisfy(received -> {
            assertThat(received.method()).isEqualTo("POST");
            assertThat(received.key()).isEqualTo("test-only-key");
        });
        assertThat(requests).extracting(Received::path)
                .containsExactly("/simulation/start", "/simulation/keepalive", "/simulation/stop");
        var json = new ObjectMapper().readTree(requests.element().body());
        assertThat(json.size()).isEqualTo(2);
        assertThat(json.path("trackerIds").get(0).asInt()).isEqualTo(2);
        assertThat(json.path("trackerIds").get(1).asInt()).isEqualTo(5);
        assertThat(json.path("intervalSeconds").asInt()).isEqualTo(60);
    }

    private record Received(String method, String path, String key, String body) {
    }
}
