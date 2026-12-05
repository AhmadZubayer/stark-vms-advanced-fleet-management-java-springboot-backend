package com.example.stark_vms_server.entity;

import com.example.stark_vms_server.entity.document.VehicleDocument;
import com.example.stark_vms_server.entity.vehicle.Vehicle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class VehicleDocumentTest {

    private static final LocalDate ISSUE = LocalDate.of(2026, 12, 4);
    private static final LocalDate EXPIRY = LocalDate.of(2027, 12, 4);
    private static final String KEY = "123e4567-e89b-12d3-a456-426614174000.pdf";

    @Test
    void createsPendingMetadataWithIdentityAndStorageReference() {
        VehicleDocument document = document(ISSUE, EXPIRY);

        assertNotNull(document.getId());
        assertEquals(1L, document.getVehicleId());
        assertEquals("owner@example.test", document.getOwnerUserEmail());
        assertEquals(VehicleDocument.Type.FITNESS_CERTIFICATE, document.getType());
        assertEquals(VehicleDocument.Status.PENDING_UPLOAD, document.getStatus());
        assertEquals("SUPABASE", document.getStorageProvider());
        assertEquals("vehicle-documents", document.getStorageBucket());
        assertEquals(KEY, document.getStorageKey());
        assertEquals("fitness.pdf", document.getOriginalFilename());
        assertEquals("application/pdf", document.getContentType());
        assertEquals(100, document.getFileSizeBytes());
        assertNull(document.getVersion());
    }

    @Test
    void normalizesOptionalIdentifiersWithoutInventingValues() {
        VehicleDocument document = new VehicleDocument(
                1, " owner@example.test ", VehicleDocument.Type.TAX_TOKEN,
                "   ", "  DHAKA 12-3456  ", null, null, file()
        );

        assertEquals("owner@example.test", document.getOwnerUserEmail());
        assertNull(document.getDocumentNumber());
        assertEquals("DHAKA 12-3456", document.getVehicleRegistrationNumber());
    }

    @Test
    void activatesAPendingUpload() {
        VehicleDocument document = document(ISSUE, EXPIRY);
        document.markUploaded();
        assertEquals(VehicleDocument.Status.ACTIVE, document.getStatus());
    }

    @Test
    void preventsAnActiveDocumentFromBeingActivatedAgain() {
        VehicleDocument document = document(ISSUE, EXPIRY);
        document.markUploaded();
        assertThrows(IllegalStateException.class, document::markUploaded);
    }

    @Test
    void makesDeletionRequestsRepeatableAndBlocksEditsOrReactivation() {
        VehicleDocument document = document(ISSUE, EXPIRY);
        document.markUploaded();
        document.requestDeletion();
        document.requestDeletion();

        assertEquals(VehicleDocument.Status.DELETE_PENDING, document.getStatus());
        assertThrows(IllegalStateException.class, document::markUploaded);
        assertThrows(IllegalStateException.class, () -> document.updateDetails(
                VehicleDocument.Type.INSURANCE, "POLICY-1", null, ISSUE, EXPIRY
        ));
    }

    @Test
    void permitsCleanupOfAnUnfinishedUpload() {
        VehicleDocument document = document(ISSUE, EXPIRY);
        document.requestDeletion();
        assertEquals(VehicleDocument.Status.DELETE_PENDING, document.getStatus());
    }

    @Test
    void updatesConfirmedMetadataWhileKeepingTheStorageReference() {
        VehicleDocument document = document(ISSUE, EXPIRY);
        document.markUploaded();
        document.updateDetails(
                VehicleDocument.Type.INSURANCE, " POLICY-1 ", null, null, EXPIRY
        );

        assertEquals(VehicleDocument.Type.INSURANCE, document.getType());
        assertEquals("POLICY-1", document.getDocumentNumber());
        assertNull(document.getVehicleRegistrationNumber());
        assertNull(document.getIssueDate());
        assertEquals(EXPIRY, document.getExpiryDate());
        assertEquals(KEY, document.getStorageKey());
    }

    @Test
    void rejectsExpiryBeforeIssueDate() {
        assertThrows(IllegalArgumentException.class, () -> document(EXPIRY, ISSUE));
    }

    @Test
    void keepsExistingMetadataWhenAnInvalidEditIsRejected() {
        VehicleDocument document = document(ISSUE, EXPIRY);
        document.markUploaded();

        assertThrows(IllegalArgumentException.class, () -> document.updateDetails(
                VehicleDocument.Type.INSURANCE, "OTHER", null, EXPIRY, ISSUE
        ));

        assertEquals(VehicleDocument.Type.FITNESS_CERTIFICATE, document.getType());
        assertEquals("FITNESS-1", document.getDocumentNumber());
        assertEquals(ISSUE, document.getIssueDate());
        assertEquals(EXPIRY, document.getExpiryDate());
    }

    @Test
    void requiresAVehicleAndOwner() {
        assertThrows(IllegalArgumentException.class, () -> new VehicleDocument(
                0, "owner@example.test", VehicleDocument.Type.TAX_TOKEN,
                null, null, null, null, file()
        ));
        assertThrows(IllegalArgumentException.class, () -> new VehicleDocument(
                1, " ", VehicleDocument.Type.TAX_TOKEN,
                null, null, null, null, file()
        ));
    }

    @Test
    void acceptsCaseInsensitiveDocumentTypes() {
        assertEquals(VehicleDocument.Type.ROUTE_PERMIT,
                VehicleDocument.Type.from(" route_permit "));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleDocument.Type.from("unknown"));
    }

    private VehicleDocument document(LocalDate issueDate, LocalDate expiryDate) {
        return new VehicleDocument(
                1, "owner@example.test", VehicleDocument.Type.FITNESS_CERTIFICATE,
                "FITNESS-1", "DHAKA 12-3456", issueDate, expiryDate, file()
        );
    }

    private VehicleDocument.FileDetails file() {
        return new VehicleDocument.FileDetails(
                "SUPABASE", "vehicle-documents", KEY, "fitness.pdf", "application/pdf", 100
        );
    }
}
