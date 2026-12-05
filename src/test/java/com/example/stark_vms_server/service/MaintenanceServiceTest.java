package com.example.stark_vms_server.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.stark_vms_server.dto.maintenance.MaintenanceRequest;
import com.example.stark_vms_server.entity.maintenance.MaintenanceRecord;
import com.example.stark_vms_server.entity.maintenance.MaintenanceStatus;
import com.example.stark_vms_server.entity.maintenance.MaintenanceType;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.maintenance.MaintenanceRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.service.maintenance.MaintenanceServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class MaintenanceServiceTest {

    @Mock private MaintenanceRepository records;
    @Mock private VehicleRepository vehicles;
    @InjectMocks private MaintenanceServiceImpl service;

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Dhaka"));
    private final Vehicle vehicle = new Vehicle("MAINT-1", "Brand", "Company", "Model", "CAR", "ACTIVE");

    @Test
    void createsFutureMaintenanceWithoutChangingVehicleStatus() {
        when(vehicles.findForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(records.saveAndFlush(any(MaintenanceRecord.class))).thenAnswer(call -> call.getArgument(0));

        var response = service.create(1L, request(today.plusDays(1)));

        assertThat(response.status()).isEqualTo(MaintenanceStatus.SCHEDULED);
        assertThat(response.vendorName()).isEqualTo("Workshop");
        assertThat(vehicle.getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void rejectsPastDateBeforeSaving() {
        when(vehicles.findForUpdate(1L)).thenReturn(Optional.of(vehicle));

        assertThatThrownBy(() -> service.create(1L, request(today.minusDays(1))))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(records);
    }

    @Test
    void rejectsUnsupportedSortBeforeQuerying() {
        assertThatThrownBy(() -> service.getHistory(1L, PageRequest.of(0, 10, Sort.by("unknown"))))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(records, vehicles);
    }

    @Test
    void schedulerStartsAnOverdueRecordOnAnActiveVehicle() {
        var record = new MaintenanceRecord(
                vehicle, today.minusDays(1), MaintenanceType.INSPECTION, BigDecimal.ZERO, null, null);
        when(records.findDueIds(MaintenanceStatus.SCHEDULED, today)).thenReturn(List.of(5L));
        when(records.findVehicleId(5L)).thenReturn(Optional.of(1L));
        when(vehicles.findForUpdate(1L)).thenReturn(Optional.of(vehicle));
        when(records.findById(5L)).thenReturn(Optional.of(record));

        service.startDueMaintenance();

        assertThat(record.getStatus()).isEqualTo(MaintenanceStatus.IN_PROGRESS);
        assertThat(vehicle.getStatus()).isEqualTo("MAINTENANCE");
        verify(vehicles).findForUpdate(1L);
    }

    private static MaintenanceRequest request(LocalDate date) {
        return new MaintenanceRequest(date, MaintenanceType.OIL_CHANGE,
                new BigDecimal("20.50"), "Workshop", "Replaced filter");
    }
}
