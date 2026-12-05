package com.example.stark_vms_server.controller.drivers;

import com.example.stark_vms_server.entity.drivers.DriverStatus;
import com.example.stark_vms_server.repository.drivers.DriverRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/drivers/assignment-options")
public class AssignmentOptionsController {
    private final DriverRepository drivers;
    private final VehicleRepository vehicles;

    public AssignmentOptionsController(DriverRepository drivers, VehicleRepository vehicles) {
        this.drivers = drivers;
        this.vehicles = vehicles;
    }

    @GetMapping("/drivers")
    public PagedModel<Option> drivers(@RequestParam(defaultValue = "") @Size(max = 64) String q,
                                      @PageableDefault(size = 20) Pageable pageable) {
        var page = page(pageable, "fullName");
        var today = LocalDate.now(ZoneId.of("Asia/Dhaka"));
        return new PagedModel<>(drivers.findAvailable(search(q), DriverStatus.ACTIVE, today, page)
                .map(driver -> new Option(driver.getId(), driver.getFullName())));
    }

    @GetMapping("/vehicles")
    public PagedModel<Option> vehicles(@RequestParam(defaultValue = "") @Size(max = 64) String q,
                                       @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(vehicles.findAvailableForAssignment(search(q), page(pageable, "vehicleNumber"))
                .map(vehicle -> new Option(vehicle.getId(), vehicle.getVehicleNumber())));
    }

    private static PageRequest page(Pageable pageable, String primarySort) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(primarySort, "id"));
    }

    private static String search(String input) {
        String term = input.strip().toLowerCase(Locale.ROOT);
        return term.isEmpty() ? "" : "%" + term + "%";
    }

    public record Option(long id, String label) {
    }
}
