package com.example.stark_vms_server.service.maintenance;

import com.example.stark_vms_server.dto.MaintenanceRequest;
import com.example.stark_vms_server.dto.MaintenanceResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MaintenanceService {
    MaintenanceResponse create(Long vehicleId, MaintenanceRequest request);
    MaintenanceResponse update(Long id, MaintenanceRequest request);
    MaintenanceResponse getById(Long id);
    Page<MaintenanceResponse> getHistory(Long vehicleId, Pageable pageable);
    MaintenanceResponse complete(Long id);
    MaintenanceResponse cancel(Long id);
    void delete(Long id);
    void startDueMaintenance();
}