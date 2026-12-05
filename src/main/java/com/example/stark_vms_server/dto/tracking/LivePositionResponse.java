package com.example.stark_vms_server.dto.tracking;

import java.time.Instant;

public record LivePositionResponse(
        long trackerId,
        long vehicleId,
        String vehicleNumber,
        String vehicleStatus,
        String driverName,
        Double lat,
        Double lng,
        Double speedKmh,
        Integer heading,
        Instant lastUpdate,
        boolean online,
        long runtimeTodaySeconds,
        long idleTodaySeconds,
        long movingTodaySeconds,
        String runtimeToday,
        String idleToday
) {
}
