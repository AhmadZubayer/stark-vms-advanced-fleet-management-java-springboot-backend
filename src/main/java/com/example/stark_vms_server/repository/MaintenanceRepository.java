package com.example.stark_vms_server.repository;

import com.example.stark_vms_server.entity.MaintenanceRecord;
import com.example.stark_vms_server.entity.MaintenanceStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MaintenanceRepository extends JpaRepository<MaintenanceRecord, Long> {

    @EntityGraph(attributePaths = "vehicle")
    Page<MaintenanceRecord> findByVehicleId(Long vehicleId, Pageable pageable);

    @Query("select record.vehicle.id from MaintenanceRecord record where record.id = :id")
    Optional<Long> findVehicleId(@Param("id") long id);

    boolean existsByVehicleIdAndStatus(Long vehicleId, MaintenanceStatus status);

    @Query("""
           select r.id from MaintenanceRecord r
           where r.status = :status and r.maintenanceDate <= :date
           order by r.vehicle.id, r.maintenanceDate, r.id
           """)
    List<Long> findDueIds(@Param("status") MaintenanceStatus status,
                                    @Param("date") LocalDate date);
}