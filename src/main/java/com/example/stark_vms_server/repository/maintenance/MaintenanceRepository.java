package com.example.stark_vms_server.repository.maintenance;

import com.example.stark_vms_server.entity.maintenance.MaintenanceRecord;
import com.example.stark_vms_server.entity.maintenance.MaintenanceStatus;
import java.math.BigDecimal;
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

    @EntityGraph(attributePaths = "vehicle")
    @Query("""
           select r from MaintenanceRecord r
           where (:status is null or r.status = :status)
             and (:q = '' or locate(:q, lower(r.vehicle.vehicleNumber)) > 0
                          or locate(:q, lower(r.vendorName)) > 0)
           """)
    Page<MaintenanceRecord> search(@Param("q") String query, @Param("status") MaintenanceStatus status,
                                   Pageable pageable);

    interface StatusTotal {
        MaintenanceStatus getStatus();
        long getTotal();
    }

    @Query("select r.status as status, count(r) as total from MaintenanceRecord r group by r.status")
    List<StatusTotal> countByStatus();

    @Query("select sum(r.cost) from MaintenanceRecord r where r.status = :status")
    Optional<BigDecimal> sumCost(@Param("status") MaintenanceStatus status);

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