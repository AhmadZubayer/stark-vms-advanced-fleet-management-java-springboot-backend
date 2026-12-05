package com.example.stark_vms_server.dto.maintenance;

import com.example.stark_vms_server.entity.maintenance.MaintenanceType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record MaintenanceRequest(
        @NotNull(message = "Maintenance date is required") LocalDate maintenanceDate,
        @NotNull(message = "Type is required") MaintenanceType type,
        @NotNull(message = "Cost is required")
        @DecimalMin(value = "0.0", message = "Cost cannot be negative")
        @Digits(integer = 10, fraction = 2) BigDecimal cost,
        @Size(max = 150) String vendorName,
        String notes
) {}