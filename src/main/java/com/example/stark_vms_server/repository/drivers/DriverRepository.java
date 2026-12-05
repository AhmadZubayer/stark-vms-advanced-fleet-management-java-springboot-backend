package com.example.stark_vms_server.repository.drivers;

import com.example.stark_vms_server.entity.drivers.Driver;
import com.example.stark_vms_server.entity.drivers.DriverStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DriverRepository extends JpaRepository<Driver, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Driver d where d.id = :id")
    Optional<Driver> findForUpdate(@Param("id") long id);

    @Query("""
           select d from Driver d
           where d.status = :status and d.licenseExpiryDate >= :today
             and (:q = '' or lower(d.fullName) like :q)
             and not exists (
                select a.id from VehicleDriverAssignment a
                where a.driver = d and a.unassignedAt is null
             )
           """)
    Page<Driver> findAvailable(@Param("q") String q, @Param("status") DriverStatus status,
                               @Param("today") LocalDate today, Pageable pageable);

    boolean existsByLicenseNumberIgnoreCase(String licenseNumber);
    boolean existsByLicenseNumberIgnoreCaseAndIdNot(String licenseNumber, Long id);

    @Query("""
           select d from Driver d
           where (:status is null or d.status = :status)
             and (:q = '' or lower(d.fullName) like :q
                          or d.phone like :q
                          or lower(d.licenseNumber) like :q)
           """)
    Page<Driver> search(@Param("q") String q,
                        @Param("status") DriverStatus status,
                        Pageable pageable);
}