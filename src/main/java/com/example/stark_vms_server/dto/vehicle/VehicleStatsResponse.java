package com.example.stark_vms_server.dto.vehicle;

import java.util.Map;

public record VehicleStatsResponse(long total, Map<String, Long> byStatus) {
}
