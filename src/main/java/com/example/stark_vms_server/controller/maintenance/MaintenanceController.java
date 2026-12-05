package com.example.stark_vms_server.controller.maintenance;

import com.example.stark_vms_server.dto.maintenance.MaintenanceRequest;
import com.example.stark_vms_server.dto.maintenance.MaintenanceResponse;
import com.example.stark_vms_server.service.maintenance.MaintenanceService;
import com.example.stark_vms_server.entity.maintenance.MaintenanceStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class MaintenanceController {

    private final MaintenanceService service;

    public MaintenanceController(MaintenanceService service) {
        this.service = service;
    }

    @PostMapping("/vehicles/{vehicleId}/maintenance")
    public ResponseEntity<MaintenanceResponse> create(@PathVariable Long vehicleId,
                                                      @Valid @RequestBody MaintenanceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(vehicleId, request));
    }

    @PostMapping("/vehicles/{vehicleId}/maintenance/completed")
    public ResponseEntity<MaintenanceResponse> recordCompleted(@PathVariable Long vehicleId,
                                                              @Valid @RequestBody MaintenanceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.recordCompleted(vehicleId, request));
    }

    @GetMapping("/maintenance")
    public PagedModel<MaintenanceResponse> search(
            @RequestParam(required = false) @Size(max = 64) String q,
            @RequestParam(required = false) MaintenanceStatus status,
            @PageableDefault(size = 20, sort = "maintenanceDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(service.search(q, status, pageable));
    }

    @GetMapping("/vehicles/{vehicleId}/maintenance")
    public Page<MaintenanceResponse> history(
            @PathVariable Long vehicleId,
            @PageableDefault(size = 10, sort = "maintenanceDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.getHistory(vehicleId, pageable);
    }

    @GetMapping("/maintenance/{id}")
    public MaintenanceResponse get(@PathVariable Long id) {
        return service.getById(id);
    }

    @PutMapping("/maintenance/{id}")
    public MaintenanceResponse update(@PathVariable Long id,
                                      @Valid @RequestBody MaintenanceRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/maintenance/{id}/complete")
    public MaintenanceResponse complete(@PathVariable Long id) {
        return service.complete(id);
    }

    @PatchMapping("/maintenance/{id}/cancel")
    public MaintenanceResponse cancel(@PathVariable Long id) {
        return service.cancel(id);
    }

    @DeleteMapping("/maintenance/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}