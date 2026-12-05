package com.example.stark_vms_server.entity.document;

import com.example.stark_vms_server.entity.vehicle.Vehicle;

import com.fasterxml.jackson.annotation.JsonCreator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "vehicle_documents", uniqueConstraints = @UniqueConstraint(
        name = "uq_vehicle_documents_storage_object",
        columnNames = {"storage_provider", "storage_bucket", "storage_key"}
))
public class VehicleDocument {

    @Id
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    @Column(name = "owner_user_email", nullable = false, length = 80)
    private String ownerUserEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Type type;

    @Column(name = "document_number", length = 64)
    private String documentNumber;

    @Column(name = "vehicle_registration_number", length = 64)
    private String vehicleRegistrationNumber;

    @Column(name = "issue_date")
    private LocalDate issueDate;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "storage_provider", nullable = false, length = 32)
    private String storageProvider;

    @Column(name = "storage_bucket", nullable = false, length = 100)
    private String storageBucket;

    @Column(name = "storage_key", nullable = false, length = 100)
    private String storageKey;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 64)
    private String contentType;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Status status;

    @Version
    @Column(nullable = false)
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected VehicleDocument() {
    }

    public VehicleDocument(
            long vehicleId, String ownerUserEmail, Type type,
            String documentNumber, String vehicleRegistrationNumber,
            LocalDate issueDate, LocalDate expiryDate, FileDetails file
    ) {
        this(UUID.randomUUID(), vehicleId, ownerUserEmail, type, documentNumber,
                vehicleRegistrationNumber, issueDate, expiryDate, file);
    }

    public VehicleDocument(
            UUID id, long vehicleId, String ownerUserEmail, Type type,
            String documentNumber, String vehicleRegistrationNumber,
            LocalDate issueDate, LocalDate expiryDate, FileDetails file
    ) {
        if (vehicleId < 1) {
            throw new IllegalArgumentException("A persisted vehicle is required.");
        }
        if (ownerUserEmail == null || ownerUserEmail.isBlank()) {
            throw new IllegalArgumentException("A document owner is required.");
        }
        Objects.requireNonNull(file, "File details are required.");
        checkDates(issueDate, expiryDate);

        this.id = Objects.requireNonNull(id, "A document ID is required.");
        this.vehicleId = vehicleId;
        this.ownerUserEmail = ownerUserEmail.strip();
        this.type = Objects.requireNonNull(type, "A document type is required.");
        this.documentNumber = optionalText(documentNumber);
        this.vehicleRegistrationNumber = optionalText(vehicleRegistrationNumber);
        this.issueDate = issueDate;
        this.expiryDate = expiryDate;
        storageProvider = file.storageProvider();
        storageBucket = file.storageBucket();
        storageKey = file.storageKey();
        originalFilename = file.originalFilename();
        contentType = file.contentType();
        fileSizeBytes = file.size();
        status = Status.PENDING_UPLOAD;
    }

    public void markUploaded() {
        if (status != Status.PENDING_UPLOAD) {
            throw new IllegalStateException("Only a pending upload can become active.");
        }
        status = Status.ACTIVE;
    }

    public void requestDeletion() {
        status = Status.DELETE_PENDING;
    }

    public void updateDetails(
            Type type, String documentNumber, String vehicleRegistrationNumber,
            LocalDate issueDate, LocalDate expiryDate
    ) {
        if (status != Status.ACTIVE) {
            throw new IllegalStateException("Only an active document can be edited.");
        }
        setDetails(type, documentNumber, vehicleRegistrationNumber, issueDate, expiryDate);
    }

    public void revisePendingDetails(
            Type type, String documentNumber, String vehicleRegistrationNumber,
            LocalDate issueDate, LocalDate expiryDate
    ) {
        if (status != Status.PENDING_UPLOAD) {
            throw new IllegalStateException("Only a pending document can be revised.");
        }
        setDetails(type, documentNumber, vehicleRegistrationNumber, issueDate, expiryDate);
    }

    private void setDetails(Type type, String documentNumber, String vehicleRegistrationNumber,
                            LocalDate issueDate, LocalDate expiryDate) {
        checkDates(issueDate, expiryDate);
        this.type = Objects.requireNonNull(type, "A document type is required.");
        this.documentNumber = optionalText(documentNumber);
        this.vehicleRegistrationNumber = optionalText(vehicleRegistrationNumber);
        this.issueDate = issueDate;
        this.expiryDate = expiryDate;
    }

    private static void checkDates(LocalDate issueDate, LocalDate expiryDate) {
        if (issueDate != null && expiryDate != null && expiryDate.isBefore(issueDate)) {
            throw new IllegalArgumentException("Expiry date cannot precede issue date.");
        }
    }

    private static String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public UUID getId() {
        return id;
    }

    public Long getVehicleId() {
        return vehicleId;
    }

    public String getOwnerUserEmail() {
        return ownerUserEmail;
    }

    public Type getType() {
        return type;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public String getVehicleRegistrationNumber() {
        return vehicleRegistrationNumber;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public String getStorageProvider() {
        return storageProvider;
    }

    public String getStorageBucket() {
        return storageBucket;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getFileSizeBytes() {
        return fileSizeBytes;
    }

    public Status getStatus() {
        return status;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }


    public record FileDetails(
            String storageProvider, String storageBucket, String storageKey,
            String originalFilename, String contentType, long size
    ) {
    }

    public enum Type {
        REGISTRATION_CERTIFICATE, FITNESS_CERTIFICATE, TAX_TOKEN, INSURANCE, ROUTE_PERMIT, OTHER;

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Type from(String value) {
            return value == null ? null : valueOf(value.strip().toUpperCase(Locale.ROOT));
        }
    }

    public enum Status {
        PENDING_UPLOAD, ACTIVE, DELETE_PENDING
    }
}
