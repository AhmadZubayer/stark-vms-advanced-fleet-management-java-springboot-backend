package com.example.stark_vms_server.service.dashboard;

import com.example.stark_vms_server.dto.dashboard.DashboardSummary;
import com.example.stark_vms_server.dto.document.DocumentExpiry;
import com.example.stark_vms_server.entity.document.VehicleDocument;
import com.example.stark_vms_server.entity.maintenance.MaintenanceStatus;
import com.example.stark_vms_server.repository.document.VehicleDocumentRepository;
import com.example.stark_vms_server.repository.maintenance.MaintenanceRepository;
import com.example.stark_vms_server.service.vehicle.VehicleService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardService {
    private final VehicleService vehicles;
    private final VehicleDocumentRepository documents;
    private final MaintenanceRepository maintenance;

    public DashboardService(VehicleService vehicles, VehicleDocumentRepository documents,
                            MaintenanceRepository maintenance) {
        this.vehicles = vehicles;
        this.documents = documents;
        this.maintenance = maintenance;
    }

    public DashboardSummary summarize(String owner) {
        LocalDate today = DocumentExpiry.today();
        var active = VehicleDocument.Status.ACTIVE;
        var documentStats = new DashboardSummary.Documents(
                documents.countByOwnerUserEmailAndStatus(owner, active),
                documents.countByOwnerUserEmailAndStatusAndExpiryDateBefore(owner, active, today),
                documents.countByOwnerUserEmailAndStatusAndExpiryDateBetween(
                        owner, active, today, today.plusDays(DocumentExpiry.WARNING_DAYS)),
                DocumentExpiry.WARNING_DAYS);

        var byStatus = new LinkedHashMap<String, Long>();
        for (var status : MaintenanceStatus.values()) {
            byStatus.put(status.name(), 0L);
        }
        for (var row : maintenance.countByStatus()) {
            byStatus.put(row.getStatus().name(), row.getTotal());
        }
        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        var maintenanceStats = new DashboardSummary.Maintenance(total, byStatus,
                maintenance.sumCost(MaintenanceStatus.COMPLETED).orElse(BigDecimal.ZERO));
        return new DashboardSummary(vehicles.stats(), documentStats, maintenanceStats);
    }
}
