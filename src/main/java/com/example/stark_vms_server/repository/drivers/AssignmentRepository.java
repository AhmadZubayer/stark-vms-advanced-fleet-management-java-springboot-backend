package com.example.stark_vms_server.repository.drivers;

import com.example.stark_vms_server.entity.drivers.VehicleDriverAssignment;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssignmentRepository extends JpaRepository<VehicleDriverAssignment, Long> {

    @EntityGraph(attributePaths = {"vehicle", "driver", "assignedBy"})
    Optional<VehicleDriverAssignment> findByVehicleIdAndUnassignedAtIsNull(Long vehicleId);

    @EntityGraph(attributePaths = {"vehicle", "driver", "assignedBy"})
    Optional<VehicleDriverAssignment> findByDriverIdAndUnassignedAtIsNull(Long driverId);

    @EntityGraph(attributePaths = {"vehicle"})
    List<VehicleDriverAssignment> findByDriverIdInAndUnassignedAtIsNull(Collection<Long> driverIds);

    @EntityGraph(attributePaths = {"vehicle", "driver"})
    List<VehicleDriverAssignment> findByVehicleIdInAndUnassignedAtIsNull(Collection<Long> vehicleIds);

    boolean existsByDriverId(Long driverId);

    @EntityGraph(attributePaths = {"vehicle", "driver", "assignedBy"})
    Page<VehicleDriverAssignment> findByVehicleId(Long vehicleId, Pageable pageable);

    @EntityGraph(attributePaths = {"vehicle", "driver", "assignedBy"})
    Page<VehicleDriverAssignment> findByDriverId(Long driverId, Pageable pageable);
}