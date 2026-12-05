package com.example.stark_vms_server.service.tracking;

import static com.example.stark_vms_server.exception.GlobalExceptionHandler.trackingConflict;

import com.example.stark_vms_server.config.tracking.TrackingProperties;
import com.example.stark_vms_server.entity.tracking.TrackedVehicle;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.drivers.AssignmentRepository;
import com.example.stark_vms_server.repository.tracking.TrackedVehicleRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrackingMetadata {

    private final TrackedVehicleRepository tracked;
    private final VehicleRepository vehicles;
    private final AssignmentRepository assignments;
    private final TrackingProperties properties;

    public TrackingMetadata(TrackedVehicleRepository tracked, VehicleRepository vehicles,
                            AssignmentRepository assignments, TrackingProperties properties) {
        this.tracked = tracked;
        this.vehicles = vehicles;
        this.assignments = assignments;
        this.properties = properties;
    }

    @Transactional
    public List<Long> allocate() {
        tracked.lockAllocation();
        int limit = properties.maxVehicles();
        var rows = new ArrayList<>(tracked.findByOrderByIdAsc(PageRequest.of(0, limit)));
        if (rows.size() < limit) {
            var existingIds = new HashSet<Long>();
            rows.forEach(row -> existingIds.add(row.getVehicle().getId()));
            var active = vehicles.findByStatus(Vehicle.Status.ACTIVE.name(),
                    PageRequest.of(0, limit * 2, Sort.by("id")));
            active.stream()
                    .filter(vehicle -> !existingIds.contains(vehicle.getId()))
                    .limit(limit - rows.size())
                    .map(TrackedVehicle::new)
                    .map(tracked::save)
                    .forEach(rows::add);
        }
        if (rows.isEmpty()) {
            throw trackingConflict("No ACTIVE vehicles available to track.");
        }
        return rows.stream().map(TrackedVehicle::getId).toList();
    }

    @Transactional(readOnly = true)
    public List<Tracker> load() {
        var rows = tracked.findByOrderByIdAsc(PageRequest.of(0, properties.maxVehicles()));
        if (rows.isEmpty()) {
            return List.of();
        }
        var ids = rows.stream().map(row -> row.getVehicle().getId()).toList();
        var drivers = new HashMap<Long, String>();
        assignments.findByVehicleIdInAndUnassignedAtIsNull(ids).forEach(assignment ->
                drivers.put(assignment.getVehicle().getId(), assignment.getDriver().getFullName()));
        return rows.stream().map(row -> {
            Vehicle vehicle = row.getVehicle();
            return new Tracker(row.getId(), vehicle.getId(), vehicle.getVehicleNumber(),
                    vehicle.getStatus(), drivers.get(vehicle.getId()));
        }).toList();
    }

    public record Tracker(long id, long vehicleId, String number, String status, String driver) {
    }
}
