package com.example.stark_vms_server.service.tracking;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.stark_vms_server.service.tracking.TrackingMetadata.Tracker;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TrackingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");
    private static final Tracker TRACKER = new Tracker(3, 42, "TEST-42", "ACTIVE", "Test Driver");

    @Test
    void formatsStatsAndKeepsAValidPingOnlineThroughTheFreshnessBoundary() {
        var position = TrackingService.position(TRACKER, Map.of(
                "lat", "23.75", "lng", "90.40", "speed", "13.5", "heading", "245",
                "ts", Long.toString(NOW.minusSeconds(150).getEpochSecond())),
                Map.of("runtime", "12310", "idle", "61"), NOW, 150);

        assertThat(position.online()).isTrue();
        assertThat(position.vehicleId()).isEqualTo(42);
        assertThat(position.driverName()).isEqualTo("Test Driver");
        assertThat(position.speedKmh()).isEqualTo(13.5);
        assertThat(position.heading()).isEqualTo(245);
        assertThat(position.runtimeToday()).isEqualTo("03:25:10");
        assertThat(position.idleToday()).isEqualTo("00:01:01");
        assertThat(position.movingTodaySeconds()).isEqualTo(12249);
    }

    @Test
    void staleMissingAndMalformedPositionsRemainOffline() {
        var stale = TrackingService.position(TRACKER, Map.of("lat", "23", "lng", "90",
                "ts", Long.toString(NOW.minusSeconds(151).getEpochSecond())),
                Map.of(), NOW, 150);
        var missing = TrackingService.position(TRACKER, Map.of(), Map.of(), NOW, 150);
        var malformed = TrackingService.position(TRACKER, Map.of("lat", "NaN", "lng", "200",
                "heading", "bad", "ts", "999999999999999999999"),
                Map.of("runtime", "bad", "idle", "100"), NOW, 150);

        assertThat(stale.online()).isFalse();
        assertThat(stale.lat()).isEqualTo(23.0);
        assertThat(missing.online()).isFalse();
        assertThat(missing.lastUpdate()).isNull();
        assertThat(malformed.online()).isFalse();
        assertThat(malformed.lat()).isNull();
        assertThat(malformed.lng()).isNull();
        assertThat(malformed.heading()).isNull();
        assertThat(malformed.lastUpdate()).isNull();
        assertThat(malformed.movingTodaySeconds()).isZero();
    }
}
