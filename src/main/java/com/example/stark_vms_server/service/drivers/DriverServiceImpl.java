package com.example.stark_vms_server.service.drivers;

import com.example.stark_vms_server.dto.drivers.DriverRequest;
import com.example.stark_vms_server.dto.drivers.DriverResponse;
import com.example.stark_vms_server.dto.drivers.ExpiryStatus;
import com.example.stark_vms_server.entity.drivers.Driver;
import com.example.stark_vms_server.entity.drivers.DriverFileType;
import com.example.stark_vms_server.entity.drivers.DriverStatus;
import com.example.stark_vms_server.entity.drivers.VehicleDriverAssignment;
import com.example.stark_vms_server.exception.GlobalExceptionHandler;
import com.example.stark_vms_server.repository.drivers.AssignmentRepository;
import com.example.stark_vms_server.repository.drivers.DriverRepository;
import java.net.URI;
import java.util.Locale;
import com.example.stark_vms_server.storage.FleetFileStorage;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class DriverServiceImpl implements DriverService {

    private static final Set<String> SORTABLE =
            Set.of("fullName", "licenseExpiryDate", "status", "createdAt");
    private static final int EXPIRING_DAYS = 30;
    private static final ZoneId ZONE = ZoneId.of("Asia/Dhaka");

    private final DriverRepository repo;
    private final AssignmentRepository assignmentRepo;
    private final FleetFileStorage storage;

    public DriverServiceImpl(DriverRepository repo, AssignmentRepository assignmentRepo, FleetFileStorage storage) {
        this.repo = repo;
        this.assignmentRepo = assignmentRepo;
        this.storage = storage;
    }

    @Override
    public DriverResponse create(DriverRequest r) {
        if (repo.existsByLicenseNumberIgnoreCase(r.licenseNumber().strip())) {
            throw GlobalExceptionHandler.driverConflict("A driver with that license number already exists.");
        }
        Driver d = new Driver(DriverStatus.ACTIVE);
        apply(d, r);
        return toResponse(repo.saveAndFlush(d), null);
    }

    @Override
    public DriverResponse update(Long id, DriverRequest r) {
        Driver d = findForUpdate(id);
        if (repo.existsByLicenseNumberIgnoreCaseAndIdNot(r.licenseNumber().strip(), id)) {
            throw GlobalExceptionHandler.driverConflict("A driver with that license number already exists.");
        }
        apply(d, r);
        repo.flush();
        return toResponse(d, currentAssignment(id));
    }

    @Override
    @Transactional(readOnly = true)
    public DriverResponse getById(Long id) {
        return toResponse(find(id), currentAssignment(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DriverResponse> list(String q, DriverStatus status, Pageable pageable) {
        if (pageable.isPaged() && pageable.getOffset() > Integer.MAX_VALUE) {
            throw GlobalExceptionHandler.pageOffsetTooLarge();
        }
        for (Sort.Order o : pageable.getSort()) {
            if (!SORTABLE.contains(o.getProperty())) {
                throw GlobalExceptionHandler.unsortableProperty(o.getProperty());
            }
        }
        String pattern = (q == null || q.isBlank()) ? "" : "%" + q.strip().toLowerCase(Locale.ROOT) + "%";
        Page<Driver> page = repo.search(pattern, status, pageable);

        // one query for all current vehicles on this page
        List<Long> ids = page.getContent().stream().map(Driver::getId).toList();
        Map<Long, VehicleDriverAssignment> active = ids.isEmpty() ? Map.of()
                : assignmentRepo.findByDriverIdInAndUnassignedAtIsNull(ids).stream()
                .collect(Collectors.toMap(a -> a.getDriver().getId(), a -> a));

        return page.map(d -> toResponse(d, active.get(d.getId())));
    }

    @Override
    public DriverResponse changeStatus(Long id, DriverStatus status) {
        Driver d = findForUpdate(id);
        VehicleDriverAssignment active = currentAssignment(id);
        if (status == DriverStatus.INACTIVE && active != null) {
            throw GlobalExceptionHandler.driverConflict(
                    "Unassign the driver from vehicle " + active.getVehicle().getVehicleNumber()
                            + " before deactivating.");
        }
        d.setStatus(status);
        repo.flush();
        return toResponse(d, active);
    }

    @Override
    public DriverResponse uploadFile(Long id, DriverFileType type, MultipartFile file) {
        Driver d = findForUpdate(id);
        String newPath = storage.replace(type == DriverFileType.PHOTO, file, fileKey(d, type));
        switch (type) {
            case PHOTO -> d.setPhotoPath(newPath);
            case NID_DOCUMENT -> d.setNidDocumentPath(newPath);
            case LICENSE_DOCUMENT -> d.setLicenseDocumentPath(newPath);
        }
        repo.flush();
        return toResponse(d, currentAssignment(id));
    }

    @Override
    public void delete(Long id) {
        Driver d = findForUpdate(id);
        if (assignmentRepo.existsByDriverId(id)) {
            throw GlobalExceptionHandler.driverConflict(
                    "This driver has assignment history. Deactivate the driver instead.");
        }
        repo.delete(d);
        for (DriverFileType type : DriverFileType.values()) {
            storage.deleteAfterCommit(fileKey(d, type));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public URI downloadFile(Long id, DriverFileType type) {
        String key = fileKey(find(id), type);
        if (key == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The driver file was not found.");
        }
        return storage.download(key, type.name().toLowerCase(Locale.ROOT));
    }

    private void apply(Driver driver, DriverRequest request) {
        driver.updateDetails(request.fullName().strip(), request.phone().strip(), request.email(),
                request.licenseNumber().strip(), request.licenseType(), request.licenseExpiryDate(),
                request.nidNumber(), request.dateOfBirth(), request.address());
    }

    private String fileKey(Driver driver, DriverFileType type) {
        return switch (type) {
            case PHOTO -> driver.getPhotoPath();
            case NID_DOCUMENT -> driver.getNidDocumentPath();
            case LICENSE_DOCUMENT -> driver.getLicenseDocumentPath();
        };
    }

    private Driver findForUpdate(Long id) {
        return repo.findForUpdate(id).orElseThrow(() -> GlobalExceptionHandler.driverNotFound(id));
    }

    private VehicleDriverAssignment currentAssignment(Long driverId) {
        return assignmentRepo.findByDriverIdAndUnassignedAtIsNull(driverId).orElse(null);
    }

    private Driver find(Long id) {
        return repo.findById(id).orElseThrow(() -> GlobalExceptionHandler.driverNotFound(id));
    }

    private ExpiryStatus expiryOf(LocalDate date) {
        LocalDate today = LocalDate.now(ZONE);
        if (date.isBefore(today)) return ExpiryStatus.EXPIRED;
        if (!date.isAfter(today.plusDays(EXPIRING_DAYS))) return ExpiryStatus.EXPIRING_SOON;
        return ExpiryStatus.VALID;
    }

    private DriverResponse toResponse(Driver d, VehicleDriverAssignment a) {
        return new DriverResponse(
                d.getId(), d.getFullName(), d.getPhone(), d.getEmail(),
                d.getLicenseNumber(), d.getLicenseType(),
                d.getLicenseExpiryDate(), expiryOf(d.getLicenseExpiryDate()),
                d.getNidNumber(), d.getDateOfBirth(), d.getAddress(),
                d.getStatus(),
                d.getPhotoPath(), d.getNidDocumentPath(), d.getLicenseDocumentPath(),
                a == null ? null : a.getVehicle().getId(),
                a == null ? null : a.getVehicle().getVehicleNumber(),
                d.getCreatedAt(), d.getUpdatedAt());
    }
}