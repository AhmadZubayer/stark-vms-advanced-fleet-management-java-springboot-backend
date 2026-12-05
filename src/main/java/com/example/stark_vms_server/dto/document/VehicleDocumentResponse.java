package com.example.stark_vms_server.dto.document;

import com.example.stark_vms_server.entity.document.VehicleDocument;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record VehicleDocumentResponse(
        UUID id,
        Long vehicleId,
        VehicleDocument.Type type,
        String documentNumber,
        String vehicleRegistrationNumber,
        LocalDate issueDate,
        LocalDate expiryDate,
        String originalFilename,
        String contentType,
        long fileSizeBytes,
        VehicleDocument.Status status,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
    public static VehicleDocumentResponse from(VehicleDocument document) {
        return new VehicleDocumentResponse(
                document.getId(), document.getVehicleId(), document.getType(),
                document.getDocumentNumber(), document.getVehicleRegistrationNumber(),
                document.getIssueDate(), document.getExpiryDate(),
                document.getOriginalFilename(), document.getContentType(),
                document.getFileSizeBytes(), document.getStatus(), document.getVersion(),
                document.getCreatedAt(), document.getUpdatedAt()
        );
    }
}
