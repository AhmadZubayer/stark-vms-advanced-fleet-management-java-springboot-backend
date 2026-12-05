package com.example.stark_vms_server.repository.tracking;

import com.example.stark_vms_server.entity.tracking.TrackedVehicle;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TrackedVehicleRepository extends JpaRepository<TrackedVehicle, Long> {

    @EntityGraph(attributePaths = "vehicle")
    List<TrackedVehicle> findByOrderByIdAsc(Pageable pageable);

    // Serialize allocation even when no tracker rows exist yet.
    @Modifying
    @Query(value = "LOCK TABLE tracked_vehicles IN SHARE ROW EXCLUSIVE MODE", nativeQuery = true)
    void lockAllocation();
}
