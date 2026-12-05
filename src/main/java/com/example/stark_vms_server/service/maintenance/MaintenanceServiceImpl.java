package com.example.stark_vms_server.service.maintenance;

import static com.example.stark_vms_server.exception.GlobalExceptionHandler.invalidMaintenanceDate;
import static com.example.stark_vms_server.exception.GlobalExceptionHandler.invalidMaintenanceState;
import static com.example.stark_vms_server.exception.GlobalExceptionHandler.maintenanceNotFound;
import static com.example.stark_vms_server.exception.GlobalExceptionHandler.vehicleNotFound;

import com.example.stark_vms_server.dto.maintenance.MaintenanceRequest;
import com.example.stark_vms_server.dto.maintenance.MaintenanceResponse;
import com.example.stark_vms_server.entity.maintenance.MaintenanceRecord;
import com.example.stark_vms_server.entity.maintenance.MaintenanceStatus;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.maintenance.MaintenanceRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.example.stark_vms_server.service.PageablePolicy;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MaintenanceServiceImpl implements MaintenanceService {

    private static final ZoneId DHAKA = ZoneId.of(MaintenanceScheduler.TIME_ZONE);
    private static final Set<String> SORTABLE_PROPERTIES = Set.of(
            "id", "maintenanceDate", "cost", "status", "type", "createdAt");

    private final MaintenanceRepository repo;
    private final VehicleRepository vehicleRepo;

    public MaintenanceServiceImpl(MaintenanceRepository repo, VehicleRepository vehicleRepo) {
        this.repo = repo;
        this.vehicleRepo = vehicleRepo;
    }

    @Override
    public MaintenanceResponse create(Long vehicleId, MaintenanceRequest request) {
        Vehicle vehicle = vehicleRepo.findForUpdate(vehicleId).orElseThrow(() -> vehicleNotFound(vehicleId));
        LocalDate today = LocalDate.now(DHAKA);
        validateNotPast(request.maintenanceDate(), today);

        MaintenanceRecord record = new MaintenanceRecord(
                vehicle, request.maintenanceDate(), request.type(), request.cost(), request.vendorName(), request.notes());
        if (record.getMaintenanceDate().equals(today)) {
            tryStart(record);
        }
        return toResponse(repo.saveAndFlush(record));
    }

    @Override
    public MaintenanceResponse recordCompleted(Long vehicleId, MaintenanceRequest request) {
        Vehicle vehicle = vehicleRepo.findForUpdate(vehicleId).orElseThrow(() -> vehicleNotFound(vehicleId));
        if (request.maintenanceDate().isAfter(LocalDate.now(DHAKA))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Completed maintenance cannot have a future date.");
        }
        MaintenanceRecord record = new MaintenanceRecord(
                vehicle, request.maintenanceDate(), request.type(), request.cost(), request.vendorName(), request.notes());
        record.setStatus(MaintenanceStatus.COMPLETED);
        return toResponse(repo.saveAndFlush(record));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MaintenanceResponse> search(String query, MaintenanceStatus status, Pageable pageable) {
        String term = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        return repo.search(term, status, PageablePolicy.stable(pageable, SORTABLE_PROPERTIES)).map(this::toResponse);
    }

    @Override
    public MaintenanceResponse update(Long id, MaintenanceRequest request) {
        MaintenanceRecord record = findRecordForUpdate(id);
        if (record.getStatus() != MaintenanceStatus.SCHEDULED) {
            throw invalidMaintenanceState("Only SCHEDULED records can be edited.");
        }
        LocalDate today = LocalDate.now(DHAKA);
        if (!request.maintenanceDate().equals(record.getMaintenanceDate())) {
            validateNotPast(request.maintenanceDate(), today);
        }
        record.updateDetails(request.maintenanceDate(), request.type(), request.cost(), request.vendorName(), request.notes());

        if (!record.getMaintenanceDate().isAfter(today)) {
            tryStart(record);
        }
        repo.flush();
        return toResponse(record);
    }

    @Override
    @Transactional(readOnly = true)
    public MaintenanceResponse getById(Long id) {
        return toResponse(findRecord(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MaintenanceResponse> getHistory(Long vehicleId, Pageable pageable) {
        var validatedPage = PageablePolicy.stable(pageable, SORTABLE_PROPERTIES);
        if (!vehicleRepo.existsById(vehicleId)) {
            throw vehicleNotFound(vehicleId);
        }
        return repo.findByVehicleId(vehicleId, validatedPage).map(this::toResponse);
    }

    @Override
    public MaintenanceResponse complete(Long id) {
        MaintenanceRecord record = findRecordForUpdate(id);
        if (record.getStatus() != MaintenanceStatus.IN_PROGRESS) {
            throw invalidMaintenanceState("Only IN_PROGRESS records can be completed.");
        }
        record.setStatus(MaintenanceStatus.COMPLETED);
        repo.flush();
        releaseVehicleIfFree(record.getVehicle());
        return toResponse(record);
    }

    @Override
    public MaintenanceResponse cancel(Long id) {
        MaintenanceRecord record = findRecordForUpdate(id);
        if (record.getStatus() == MaintenanceStatus.COMPLETED || record.getStatus() == MaintenanceStatus.CANCELLED) {
            throw invalidMaintenanceState("Record is already " + record.getStatus() + ".");
        }
        boolean wasInProgress = record.getStatus() == MaintenanceStatus.IN_PROGRESS;
        record.setStatus(MaintenanceStatus.CANCELLED);
        repo.flush();
        if (wasInProgress) {
            releaseVehicleIfFree(record.getVehicle());
        }
        return toResponse(record);
    }

    @Override
    public void delete(Long id) {
        MaintenanceRecord record = findRecordForUpdate(id);
        if (record.getStatus() == MaintenanceStatus.IN_PROGRESS) {
            throw invalidMaintenanceState("Cannot delete an IN_PROGRESS record. Complete or cancel it first.");
        }
        repo.delete(record);
    }

    @Override
    public void startDueMaintenance() {
        LocalDate today = LocalDate.now(DHAKA);
        for (long id : repo.findDueIds(MaintenanceStatus.SCHEDULED, today)) {
            repo.findVehicleId(id)
                    .flatMap(vehicleRepo::findForUpdate)
                    .flatMap(vehicle -> repo.findById(id))
                    .filter(record -> record.getStatus() == MaintenanceStatus.SCHEDULED)
                    .filter(record -> !record.getMaintenanceDate().isAfter(today))
                    .ifPresent(this::tryStart);
        }
    }

    /** Leave the record scheduled until the vehicle is available. */
    private void tryStart(MaintenanceRecord record) {
        Vehicle vehicle = record.getVehicle();
        if (Vehicle.Status.ACTIVE.name().equals(vehicle.getStatus())
                && !repo.existsByVehicleIdAndStatus(vehicle.getId(), MaintenanceStatus.IN_PROGRESS)) {
            record.setStatus(MaintenanceStatus.IN_PROGRESS);
            vehicle.setStatus(Vehicle.Status.MAINTENANCE);
        }
    }

    /** Preserve a vehicle status that was changed outside this maintenance flow. */
    private void releaseVehicleIfFree(Vehicle vehicle) {
        boolean hasOther = repo.existsByVehicleIdAndStatus(vehicle.getId(), MaintenanceStatus.IN_PROGRESS);
        if (Vehicle.Status.MAINTENANCE.name().equals(vehicle.getStatus()) && !hasOther) {
            vehicle.setStatus(Vehicle.Status.ACTIVE);
        }
    }

    private void validateNotPast(LocalDate date, LocalDate today) {
        if (date.isBefore(today)) {
            throw invalidMaintenanceDate();
        }
    }

    private MaintenanceRecord findRecordForUpdate(long id) {
        long vehicleId = repo.findVehicleId(id).orElseThrow(() -> maintenanceNotFound(id));
        vehicleRepo.findForUpdate(vehicleId).orElseThrow(() -> vehicleNotFound(vehicleId));
        return findRecord(id);
    }

    private MaintenanceRecord findRecord(long id) {
        return repo.findById(id).orElseThrow(() -> maintenanceNotFound(id));
    }

    private MaintenanceResponse toResponse(MaintenanceRecord record) {
        return new MaintenanceResponse(
                record.getId(),
                record.getVehicle().getId(),
                record.getVehicle().getVehicleNumber(),
                record.getMaintenanceDate(),
                record.getType(),
                record.getStatus(),
                record.getCost(),
                record.getVendorName(),
                record.getNotes(),
                record.getCreatedAt(),
                record.getUpdatedAt());
    }
}