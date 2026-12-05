package com.example.stark_vms_server.service.document;

import java.time.Duration;
import java.util.ArrayDeque;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DocumentRequestLimiter {

    private static final long WINDOW_NANOS = Duration.ofMinutes(1).toNanos();
    private static final int REQUEST_LIMIT = 30;
    private final ArrayDeque<Long> acceptedRequests = new ArrayDeque<>(REQUEST_LIMIT);

    public synchronized void acquire() {
        long now = System.nanoTime();
        while (!acceptedRequests.isEmpty() && now - acceptedRequests.getFirst() >= WINDOW_NANOS) {
            acceptedRequests.removeFirst();
        }
        if (acceptedRequests.size() >= REQUEST_LIMIT) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many document requests. Try again shortly.");
        }
        acceptedRequests.addLast(now);
    }
}
