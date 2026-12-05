package com.example.stark_vms_server.repository;

import com.example.stark_vms_server.entity.VehicleDocument;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleDocumentRepository extends JpaRepository<VehicleDocument, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select document from VehicleDocument document where document.id = :id")
    Optional<VehicleDocument> findForUpdate(@Param("id") UUID id);

    Optional<VehicleDocument> findByIdAndVehicleIdAndOwnerUserEmail(
            UUID id, long vehicleId, String ownerUserEmail
    );

    Page<VehicleDocument> findByVehicleIdAndOwnerUserEmailAndStatus(
            long vehicleId, String ownerUserEmail,
            VehicleDocument.Status status, Pageable pageable
    );

    Page<VehicleDocument> findByStatusAndUpdatedAtBefore(
            VehicleDocument.Status status, Instant updatedBefore, Pageable pageable
    );
}
