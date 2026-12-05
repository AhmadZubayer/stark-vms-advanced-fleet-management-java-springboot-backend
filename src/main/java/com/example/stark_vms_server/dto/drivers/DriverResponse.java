package com.example.stark_vms_server.dto.drivers;

import com.example.stark_vms_server.entity.drivers.DriverStatus;
import com.example.stark_vms_server.entity.drivers.LicenseType;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record DriverResponse(
        Long id, String fullName, String phone, String email,
        String licenseNumber, LicenseType licenseType,
        LocalDate licenseExpiryDate, ExpiryStatus licenseExpiryStatus,
        String nidNumber, LocalDate dateOfBirth, String address,
        DriverStatus status,
        String photoPath, String nidDocumentPath, String licenseDocumentPath,
        Long currentVehicleId, String currentVehicleNumber,
        LocalDateTime createdAt, LocalDateTime updatedAt
) {}