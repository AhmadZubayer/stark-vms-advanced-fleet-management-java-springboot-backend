package com.example.stark_vms_server.entity.maintenance;

import com.example.stark_vms_server.entity.vehicle.Vehicle;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "maintenance_records")
public class MaintenanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @Column(nullable = false)
    private LocalDate maintenanceDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MaintenanceType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenanceStatus status;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal cost;

    @Column(length = 150)
    private String vendorName;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    protected MaintenanceRecord() {
    }

    public MaintenanceRecord(Vehicle vehicle, LocalDate maintenanceDate, MaintenanceType type,
                             BigDecimal cost, String vendorName, String notes) {
        this.vehicle = vehicle;
        this.status = MaintenanceStatus.SCHEDULED;
        updateDetails(maintenanceDate, type, cost, vendorName, notes);
    }

    public void updateDetails(LocalDate maintenanceDate, MaintenanceType type, BigDecimal cost,
                              String vendorName, String notes) {
        this.maintenanceDate = maintenanceDate;
        this.type = type;
        this.cost = cost;
        this.vendorName = vendorName;
        this.notes = notes;
    }

    public void setStatus(MaintenanceStatus status) {
        this.status = status;
    }

    public Long getId() { return id; }
    public Vehicle getVehicle() { return vehicle; }
    public LocalDate getMaintenanceDate() { return maintenanceDate; }
    public MaintenanceType getType() { return type; }
    public MaintenanceStatus getStatus() { return status; }
    public BigDecimal getCost() { return cost; }
    public String getVendorName() { return vendorName; }
    public String getNotes() { return notes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}