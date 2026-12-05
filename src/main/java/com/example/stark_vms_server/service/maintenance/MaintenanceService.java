package com.example.stark_vms_server.service.maintenance;

import com.example.stark_vms_server.dto.maintenance.MaintenanceRequest;
import com.example.stark_vms_server.dto.maintenance.MaintenanceResponse;
import com.example.stark_vms_server.entity.maintenance.MaintenanceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MaintenanceService {
    MaintenanceResponse create(Long vehicleId, MaintenanceRequest request);
    MaintenanceResponse recordCompleted(Long vehicleId, MaintenanceRequest request);
    Page<MaintenanceResponse> search(String query, MaintenanceStatus status, Pageable pageable);
    MaintenanceResponse update(Long id, MaintenanceRequest request);
    MaintenanceResponse getById(Long id);
    Page<MaintenanceResponse> getHistory(Long vehicleId, Pageable pageable);
    MaintenanceResponse complete(Long id);
    MaintenanceResponse cancel(Long id);
    void delete(Long id);
    void startDueMaintenance();
}