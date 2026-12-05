package com.example.stark_vms_server.dto.document;

public record DocumentDirectoryItem(
        VehicleDocumentResponse document, String vehicleNumber, DocumentExpiry expiryStatus
) {
}
