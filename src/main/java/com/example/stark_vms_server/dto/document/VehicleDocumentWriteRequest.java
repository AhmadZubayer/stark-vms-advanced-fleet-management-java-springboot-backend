package com.example.stark_vms_server.dto.document;

import com.example.stark_vms_server.entity.document.VehicleDocument;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record VehicleDocumentWriteRequest(
        @NotNull VehicleDocument.Type type,
        @Size(max = 64) String documentNumber,
        @Size(max = 64) String vehicleRegistrationNumber,
        LocalDate issueDate,
        LocalDate expiryDate,
        @AssertTrue(message = "Review and confirm the document fields before saving.")
        boolean confirmed
) {
    @AssertTrue(message = "Expiry date cannot precede issue date.")
    public boolean isDateRangeValid() {
        return issueDate == null || expiryDate == null || !expiryDate.isBefore(issueDate);
    }
}
