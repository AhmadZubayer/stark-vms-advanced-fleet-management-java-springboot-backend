package com.example.stark_vms_server.service.drivers.assignment;

import com.example.stark_vms_server.dto.drivers.AssignDriverRequest;
import com.example.stark_vms_server.dto.drivers.AssignmentResponse;
import com.example.stark_vms_server.entity.auth.User;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.entity.drivers.Driver;
import com.example.stark_vms_server.entity.drivers.DriverStatus;
import com.example.stark_vms_server.entity.drivers.VehicleDriverAssignment;
import com.example.stark_vms_server.exception.GlobalExceptionHandler;
import com.example.stark_vms_server.repository.drivers.AssignmentRepository;
import com.example.stark_vms_server.repository.drivers.DriverRepository;
import com.example.stark_vms_server.repository.auth.UserRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AssignmentServiceImpl implements AssignmentService {

    private static final ZoneId ZONE = ZoneId.of("Asia/Dhaka");
    private static final Set<String> SORTABLE = Set.of("id", "assignedAt", "unassignedAt");

    private final AssignmentRepository repo;
    private final VehicleRepository vehicleRepo;
    private final DriverRepository driverRepo;
    private final UserRepository userRepo;

    public AssignmentServiceImpl(AssignmentRepository repo, VehicleRepository vehicleRepo,
                                 DriverRepository driverRepo, UserRepository userRepo) {
        this.repo = repo;
        this.vehicleRepo = vehicleRepo;
        this.driverRepo = driverRepo;
        this.userRepo = userRepo;
    }

    @Override
    public AssignmentResponse assign(Long vehicleId, AssignDriverRequest req, String username) {
        Vehicle vehicle = vehicleRepo.findForUpdate(vehicleId)
                .orElseThrow(() -> GlobalExceptionHandler.vehicleNotFound(vehicleId));
        Driver driver = driverRepo.findForUpdate(req.driverId())
                .orElseThrow(() -> GlobalExceptionHandler.driverNotFound(req.driverId()));

        Vehicle.Status status = Vehicle.Status.from(vehicle.getStatus());
        if (status == Vehicle.Status.INACTIVE || status == Vehicle.Status.RETIRED) {
            throw GlobalExceptionHandler.driverConflict("Cannot assign a driver to an " + status + " vehicle.");
        }
        if (driver.getStatus() != DriverStatus.ACTIVE) {
            throw GlobalExceptionHandler.driverConflict("Driver is not ACTIVE.");
        }
        if (driver.getLicenseExpiryDate().isBefore(LocalDate.now(ZONE))) {
            throw GlobalExceptionHandler.driverConflict("Driver's license has expired.");
        }

        // driver already on another vehicle? (manual unassign required)
        repo.findByDriverIdAndUnassignedAtIsNull(driver.getId()).ifPresent(a -> {
            if (!a.getVehicle().getId().equals(vehicleId)) {
                throw GlobalExceptionHandler.driverConflict(
                        "Driver is already assigned to vehicle " + a.getVehicle().getVehicleNumber()
                                + ". Unassign first.");
            }
        });

        LocalDateTime now = LocalDateTime.now(ZONE);

        // close the vehicle's current assignment (change driver)
        Optional<VehicleDriverAssignment> current = repo.findByVehicleIdAndUnassignedAtIsNull(vehicleId);
        if (current.isPresent()) {
            if (Boolean.TRUE.equals(req.requireUnassignedVehicle())) {
                throw GlobalExceptionHandler.driverConflict("This vehicle already has a driver. Select another vehicle.");
            }
            if (current.get().getDriver().getId().equals(driver.getId())) {
                throw GlobalExceptionHandler.driverConflict("This driver is already assigned to the vehicle.");
            }
            current.get().close(now);
            repo.flush(); // free the unique index before inserting the new row
        }

        User admin = userRepo.findById(username).orElseThrow(() ->
                GlobalExceptionHandler.driverConflict("The assigning account no longer exists."));
        VehicleDriverAssignment saved = repo.saveAndFlush(
                new VehicleDriverAssignment(vehicle, driver, now, admin, req.note()));
        return toResponse(saved);
    }

    @Override
    public void unassign(Long vehicleId) {
        vehicleRepo.findForUpdate(vehicleId)
                .orElseThrow(() -> GlobalExceptionHandler.vehicleNotFound(vehicleId));
        VehicleDriverAssignment a = repo.findByVehicleIdAndUnassignedAtIsNull(vehicleId)
                .orElseThrow(() -> GlobalExceptionHandler.driverConflict(
                        "This vehicle has no assigned driver."));
        a.close(LocalDateTime.now(ZONE));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AssignmentResponse> current(Long vehicleId) {
        if (!vehicleRepo.existsById(vehicleId)) {
            throw GlobalExceptionHandler.vehicleNotFound(vehicleId);
        }
        return repo.findByVehicleIdAndUnassignedAtIsNull(vehicleId).map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AssignmentResponse> vehicleHistory(Long vehicleId, Pageable pageable) {
        validateSort(pageable);
        if (!vehicleRepo.existsById(vehicleId)) {
            throw GlobalExceptionHandler.vehicleNotFound(vehicleId);
        }
        return repo.findByVehicleId(vehicleId, pageable).map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AssignmentResponse> driverHistory(Long driverId, Pageable pageable) {
        validateSort(pageable);
        if (!driverRepo.existsById(driverId)) {
            throw GlobalExceptionHandler.driverNotFound(driverId);
        }
        return repo.findByDriverId(driverId, pageable).map(this::toResponse);
    }

    private static void validateSort(Pageable pageable) {
        if (pageable.isPaged() && pageable.getOffset() > Integer.MAX_VALUE) {
            throw GlobalExceptionHandler.pageOffsetTooLarge();
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE.contains(order.getProperty())) {
                throw GlobalExceptionHandler.unsortableProperty(order.getProperty());
            }
        }
    }

    private AssignmentResponse toResponse(VehicleDriverAssignment a) {
        return new AssignmentResponse(
                a.getId(),
                a.getVehicle().getId(), a.getVehicle().getVehicleNumber(),
                a.getDriver().getId(), a.getDriver().getFullName(),
                a.getAssignedAt(), a.getUnassignedAt(),
                a.getAssignedBy() == null ? null : a.getAssignedBy().getUserEmail(),
                a.getNote());
    }
}