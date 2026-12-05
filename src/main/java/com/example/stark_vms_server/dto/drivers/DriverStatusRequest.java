package com.example.stark_vms_server.dto.drivers;

import com.example.stark_vms_server.entity.drivers.DriverStatus;
import jakarta.validation.constraints.NotNull;

public record DriverStatusRequest(@NotNull DriverStatus status) {}