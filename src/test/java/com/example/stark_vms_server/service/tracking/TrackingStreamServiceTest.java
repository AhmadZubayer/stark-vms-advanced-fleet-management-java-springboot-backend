package com.example.stark_vms_server.service.tracking;

import static org.mockito.Mockito.*;
import com.example.stark_vms_server.dto.tracking.LivePositionResponse;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class TrackingStreamServiceTest {
    @Test
    void retriesOfflineStartupAfterCooldownWhileSubscribersRemain() {
        TrackingService tracking = mock(TrackingService.class);
        SimulatorClient simulator = mock(SimulatorClient.class);
        LivePositionResponse offline = mock(LivePositionResponse.class);
        when(tracking.getLive()).thenReturn(List.of(offline));
        when(tracking.start()).thenThrow(new IllegalStateException("unavailable"));
        TrackingStreamService stream = new TrackingStreamService(tracking, simulator);
        var subscriber = stream.subscribe();
        stream.broadcast();
        verify(tracking, times(1)).start();
        ReflectionTestUtils.setField(stream, "nextStartAttempt", Instant.MIN);
        stream.broadcast();
        verify(tracking, times(2)).start();
        subscriber.complete();
    }

    @Test
    void leavesFreshPositionsRunningAndDoesNothingWithoutSubscribers() {
        TrackingService tracking = mock(TrackingService.class);
        SimulatorClient simulator = mock(SimulatorClient.class);
        LivePositionResponse online = mock(LivePositionResponse.class);
        when(online.online()).thenReturn(true);
        when(tracking.getLive()).thenReturn(List.of(online));
        TrackingStreamService stream = new TrackingStreamService(tracking, simulator);
        stream.broadcast();
        verifyNoInteractions(tracking);
        var subscriber = stream.subscribe();
        ReflectionTestUtils.setField(stream, "nextStartAttempt", Instant.MIN);
        stream.broadcast();
        verify(tracking, times(1)).start();
        subscriber.complete();
    }
}
