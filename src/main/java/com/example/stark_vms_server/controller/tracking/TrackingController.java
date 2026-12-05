package com.example.stark_vms_server.controller.tracking;

import com.example.stark_vms_server.dto.tracking.LivePositionResponse;
import com.example.stark_vms_server.service.tracking.TrackingService;
import com.example.stark_vms_server.service.tracking.TrackingStreamService;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/tracking")
public class TrackingController {

    private final TrackingService tracking;
    private final TrackingStreamService stream;

    public TrackingController(TrackingService tracking, TrackingStreamService stream) {
        this.tracking = tracking;
        this.stream = stream;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("X-Accel-Buffering", "no")
                .body(stream.subscribe());
    }

    @GetMapping("/live")
    public ResponseEntity<List<LivePositionResponse>> live() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tracking.getLive());
    }

    @PostMapping("/start")
    public Started start() {
        return new Started(tracking.start());
    }

    @PostMapping("/stop")
    public ResponseEntity<Void> stop() {
        tracking.stop();
        return ResponseEntity.noContent().build();
    }

    public record Started(List<Long> trackerIds) {
    }
}
