package com.example.stark_vms_server.dto;

import java.time.LocalDate;

public record DocumentScanResponse(
        String documentNumber,
        String vehicleRegistrationNumber,
        LocalDate issueDate,
        LocalDate expiryDate
) {
}