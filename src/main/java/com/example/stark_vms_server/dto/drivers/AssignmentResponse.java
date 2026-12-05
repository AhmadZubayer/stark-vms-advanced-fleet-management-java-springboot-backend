package com.example.stark_vms_server.dto.drivers;

import java.time.LocalDateTime;

public record AssignmentResponse(
        Long id, Long vehicleId, String vehicleNumber,
        Long driverId, String driverName,
        LocalDateTime assignedAt, LocalDateTime unassignedAt,
        String assignedBy, String note
) {}