package com.example.stark_vms_server.service.tracking;

import com.example.stark_vms_server.config.tracking.TrackingProperties;
import com.example.stark_vms_server.dto.tracking.LivePositionResponse;
import com.example.stark_vms_server.service.tracking.TrackingMetadata.Tracker;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TrackingService {

    private static final Duration METADATA_TTL = Duration.ofSeconds(60);
    private static final int SIMULATOR_INTERVAL_SECONDS = 60;

    private final StringRedisTemplate redis;
    private final TrackingMetadata metadata;
    private final SimulatorClient simulator;
    private final TrackingProperties properties;
    private List<Tracker> cached = List.of();
    private Instant validUntil = Instant.MIN;

    public TrackingService(StringRedisTemplate redis, TrackingMetadata metadata,
                           SimulatorClient simulator, TrackingProperties properties) {
        this.redis = redis;
        this.metadata = metadata;
        this.simulator = simulator;
        this.properties = properties;
    }

    public List<Long> start() {
        // Commit mapping allocation before calling the external simulator.
        List<Long> ids = metadata.allocate();
        invalidate();
        simulator.start(ids, SIMULATOR_INTERVAL_SECONDS);
        return ids;
    }

    public void stop() {
        simulator.stop();
    }

    public List<LivePositionResponse> getLive() {
        List<Tracker> trackers = trackers();
        if (trackers.isEmpty()) {
            return List.of();
        }
        var serializer = redis.getStringSerializer();
        List<Object> hashes;
        try {
            hashes = redis.executePipelined((RedisCallback<Object>) connection -> {
                for (Tracker tracker : trackers) {
                    String prefix = "tracker:" + tracker.id();
                    connection.hashCommands().hGetAll(serializer.serialize(prefix + ":loc"));
                    connection.hashCommands().hGetAll(serializer.serialize(prefix + ":stats"));
                }
                return null;
            });
        } catch (DataAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "The live tracking data store is not reachable.", exception);
        }

        Instant now = Instant.now();
        var positions = new ArrayList<LivePositionResponse>(trackers.size());
        for (int index = 0; index < trackers.size(); index++) {
            positions.add(position(trackers.get(index), hash(hashes, index * 2),
                    hash(hashes, index * 2 + 1), now, properties.onlineTimeoutSeconds()));
        }
        return List.copyOf(positions);
    }

    private synchronized List<Tracker> trackers() {
        if (!Instant.now().isBefore(validUntil)) {
            cached = metadata.load();
            validUntil = Instant.now().plus(METADATA_TTL);
        }
        return cached;
    }

    private synchronized void invalidate() {
        validUntil = Instant.MIN;
    }

    private static Map<?, ?> hash(List<Object> values, int index) {
        return index < values.size() && values.get(index) instanceof Map<?, ?> entries
                ? entries : Map.of();
    }

    static LivePositionResponse position(Tracker tracker, Map<?, ?> location, Map<?, ?> stats,
                                         Instant now, long timeoutSeconds) {
        Double latitude = decimal(location.get("lat"), -90, 90);
        Double longitude = decimal(location.get("lng"), -180, 180);
        Double speed = decimal(location.get("speed"), 0, Double.MAX_VALUE);
        Double bearing = decimal(location.get("heading"), 0, 360);
        long timestamp = whole(location.get("ts"));
        if (timestamp > Instant.MAX.getEpochSecond()) {
            timestamp = 0;
        }
        long age = now.getEpochSecond() - timestamp;
        boolean online = latitude != null && longitude != null && timestamp > 0
                && age >= 0 && age <= timeoutSeconds;
        long runtime = whole(stats.get("runtime"));
        long idle = whole(stats.get("idle"));
        return new LivePositionResponse(tracker.id(), tracker.vehicleId(), tracker.number(), tracker.status(),
                tracker.driver(), latitude, longitude, speed, bearing == null ? null : bearing.intValue(),
                timestamp == 0 ? null : Instant.ofEpochSecond(timestamp), online,
                runtime, idle, Math.max(0, runtime - idle), hms(runtime), hms(idle));
    }

    private static long whole(Object value) {
        Double number = decimal(value, 0, Long.MAX_VALUE);
        return number == null ? 0 : number.longValue();
    }

    private static Double decimal(Object value, double min, double max) {
        if (value == null) {
            return null;
        }
        try {
            double number = Double.parseDouble(value.toString());
            return number >= min && number <= max ? number : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String hms(long seconds) {
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
    }
}
