package com.example.stark_vms_server.dto.dashboard;

import com.example.stark_vms_server.dto.vehicle.VehicleStatsResponse;
import java.math.BigDecimal;
import java.util.Map;

public record DashboardSummary(VehicleStatsResponse vehicles, Documents documents, Maintenance maintenance) {
    public record Documents(long total, long expired, long expiringSoon, int warningDays) {
    }

    public record Maintenance(long total, Map<String, Long> byStatus, BigDecimal completedCost) {
    }
}
