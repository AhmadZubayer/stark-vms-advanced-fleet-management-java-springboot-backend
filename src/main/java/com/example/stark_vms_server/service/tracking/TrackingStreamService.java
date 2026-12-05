package com.example.stark_vms_server.service.tracking;

import com.example.stark_vms_server.dto.tracking.LivePositionResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Service
public class TrackingStreamService {

    private static final Logger log = LoggerFactory.getLogger(TrackingStreamService.class);

    private final TrackingService tracking;
    private final SimulatorClient simulator;
    private final Set<SseEmitter> emitters = ConcurrentHashMap.newKeySet();
    private List<LivePositionResponse> last;
    private Instant nextStartAttempt = Instant.MIN;

    public TrackingStreamService(TrackingService tracking, SimulatorClient simulator) {
        this.tracking = tracking;
        this.simulator = simulator;
    }

    public synchronized SseEmitter subscribe() {
        boolean first = emitters.isEmpty();
        var emitter = new SseEmitter(0L);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(error -> emitters.remove(emitter));
        emitters.add(emitter);
        if (first) {
            ensureStarted();
            last = read();
        }
        if (last != null) {
            send(emitter, SseEmitter.event().name("positions").data(last));
        } else {
            sendUnavailable(emitter);
        }
        return emitter;
    }

    @Scheduled(fixedDelay = 5000)
    public synchronized void broadcast() {
        if (emitters.isEmpty()) {
            return;
        }
        List<LivePositionResponse> snapshot = read();
        if (snapshot != null && !snapshot.isEmpty()
                && snapshot.stream().noneMatch(LivePositionResponse::online)) {
            ensureStarted();
        }
        if (snapshot == null) {
            if (last != null) {
                emitters.forEach(this::sendUnavailable);
                last = null;
            }
        } else if (!snapshot.equals(last)) {
            last = snapshot;
            emitters.forEach(emitter -> send(emitter, SseEmitter.event().name("positions").data(snapshot)));
        }
    }

    @Scheduled(fixedDelay = 20000)
    public void heartbeat() {
        emitters.forEach(emitter -> send(emitter, SseEmitter.event().comment("ping")));
        if (!emitters.isEmpty()) {
            try {
                simulator.keepAlive();
            } catch (RuntimeException exception) {
                log.warn("Simulator keepalive failed");
            }
        }
    }

    private void ensureStarted() {
        Instant now = Instant.now();
        if (now.isBefore(nextStartAttempt)) {
            return;
        }
        nextStartAttempt = now.plusSeconds(30);
        try {
            tracking.start();
        } catch (RuntimeException exception) {
            log.warn("Simulator start failed; retrying while subscribers remain connected");
        }
    }

    private List<LivePositionResponse> read() {
        try {
            return tracking.getLive();
        } catch (RuntimeException exception) {
            log.warn("Could not read live tracking positions");
            return null;
        }
    }

    private void sendUnavailable(SseEmitter emitter) {
        send(emitter, SseEmitter.event().name("unavailable").data("Live tracking data is temporarily unavailable."));
    }

    private void send(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException exception) {
            emitters.remove(emitter);
            emitter.complete();
        }
    }
}
