package com.example.stark_vms_server.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.stark_vms_server.dto.drivers.AssignDriverRequest;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.entity.drivers.Driver;
import com.example.stark_vms_server.entity.drivers.DriverStatus;
import com.example.stark_vms_server.entity.drivers.LicenseType;
import com.example.stark_vms_server.repository.drivers.AssignmentRepository;
import com.example.stark_vms_server.repository.drivers.DriverRepository;
import com.example.stark_vms_server.repository.auth.UserRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.service.drivers.assignment.AssignmentServiceImpl;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceTest {

    @Mock private AssignmentRepository assignments;
    @Mock private VehicleRepository vehicles;
    @Mock private DriverRepository drivers;
    @Mock private UserRepository users;
    @InjectMocks private AssignmentServiceImpl service;

    @Test
    void refusesExpiredLicenseBeforeWritingOrLookingUpAnAssignment() {
        var vehicle = new Vehicle("DRIVER-1", "Brand", "Fleet", "Model", "CAR", "ACTIVE");
        var driver = new Driver(DriverStatus.ACTIVE);
        driver.updateDetails("Driver", "01234567890", null, "ABC-123", LicenseType.LIGHT,
                LocalDate.now(ZoneId.of("Asia/Dhaka")).minusDays(1), null, null, null);
        when(vehicles.findForUpdate(1)).thenReturn(Optional.of(vehicle));
        when(drivers.findForUpdate(2)).thenReturn(Optional.of(driver));

        assertThatThrownBy(() -> service.assign(1L, new AssignDriverRequest(2L, null), "admin@example.test"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409")
                .hasMessageContaining("Driver's license has expired.");
        verifyNoInteractions(assignments, users);
    }

    @Test
    void rejectsUnknownHistorySortBeforeQuerying() {
        assertThatThrownBy(() -> service.vehicleHistory(1L, PageRequest.of(0, 10, Sort.by("unknown"))))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400")
                .hasMessageContaining("Cannot sort by 'unknown'.");
        verifyNoInteractions(assignments, vehicles);
    }
}
