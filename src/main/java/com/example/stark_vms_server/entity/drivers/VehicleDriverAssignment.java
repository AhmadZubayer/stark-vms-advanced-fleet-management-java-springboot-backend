package com.example.stark_vms_server.entity.drivers;

import com.example.stark_vms_server.entity.auth.User;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.LocalDateTime;

@Entity
@Table(name = "vehicle_driver_assignments")
public class VehicleDriverAssignment {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "driver_id")
    private Driver driver;

    @Column(nullable = false)
    private LocalDateTime assignedAt;

    private LocalDateTime unassignedAt; // null = currently active

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private User assignedBy;

    @Column(length = 255)
    private String note;

    protected VehicleDriverAssignment() {
    }

    public VehicleDriverAssignment(Vehicle vehicle, Driver driver, LocalDateTime assignedAt,
                                   User assignedBy, String note) {
        this.vehicle = vehicle;
        this.driver = driver;
        this.assignedAt = assignedAt;
        this.assignedBy = assignedBy;
        this.note = note;
    }

    public void close(LocalDateTime time) {
        unassignedAt = time;
    }

    public Long getId() {
        return id;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Driver getDriver() {
        return driver;
    }

    public LocalDateTime getAssignedAt() {
        return assignedAt;
    }

    public LocalDateTime getUnassignedAt() {
        return unassignedAt;
    }

    public User getAssignedBy() {
        return assignedBy;
    }

    public String getNote() {
        return note;
    }
}