package com.example.stark_vms_server.dto.maintenance;

import com.example.stark_vms_server.entity.maintenance.MaintenanceStatus;
import com.example.stark_vms_server.entity.maintenance.MaintenanceType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record MaintenanceResponse(
        Long id,
        Long vehicleId,
        String vehicleNumber,
        LocalDate maintenanceDate,
        MaintenanceType type,
        MaintenanceStatus status,
        BigDecimal cost,
        String vendorName,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}