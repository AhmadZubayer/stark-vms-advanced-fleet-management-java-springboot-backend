package com.example.stark_vms_server.dto.drivers;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AssignDriverRequest(
        @NotNull Long driverId,
        @Size(max = 255) String note,
        Boolean requireUnassignedVehicle
) {
    public AssignDriverRequest(Long driverId, String note) {
        this(driverId, note, false);
    }
}