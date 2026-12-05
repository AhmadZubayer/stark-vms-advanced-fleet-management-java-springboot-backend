package com.example.stark_vms_server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.stark_vms_server.entity.maintenance.MaintenanceRecord;
import com.example.stark_vms_server.entity.maintenance.MaintenanceStatus;
import com.example.stark_vms_server.entity.maintenance.MaintenanceType;
import com.example.stark_vms_server.entity.auth.User;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.maintenance.MaintenanceRepository;
import com.example.stark_vms_server.repository.auth.UserRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.service.maintenance.MaintenanceScheduler;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.config.location=classpath:/application-test.properties",
        "app.auth.admin-email=maintenance-it-admin@example.test",
        "app.auth.admin-password=maintenance-it-test-password"
})
@AutoConfigureMockMvc
class MaintenanceIT {

    private static final String ADMIN = "maintenance-it-admin@example.test";
    private static final String PASSWORD = "maintenance-it-test-password";

    @Autowired private MockMvc mvc;
    @Autowired private VehicleRepository vehicles;
    @Autowired private MaintenanceRepository records;
    @Autowired private MaintenanceScheduler scheduler;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder passwords;
    @Autowired private ObjectMapper json;

    private Vehicle vehicle;
    private Vehicle otherVehicle;
    private String userEmail;
    private String adminToken;
    private LocalDate today;

    @BeforeEach
    void setUp() throws Exception {
        vehicle = saveVehicle();
        otherVehicle = saveVehicle();
        today = LocalDate.now(ZoneId.of("Asia/Dhaka"));
        adminToken = signIn(ADMIN);
    }

    @AfterEach
    void cleanUp() {
        removeVehicle(vehicle);
        removeVehicle(otherVehicle);
        if (userEmail != null) {
            users.deleteById(userEmail);
        }
    }

    @Test
    void recordsMaintenanceAndReturnsSortedHistoryOnlyForTheRequestedVehicle() throws Exception {
        long first = create(vehicle, today.plusDays(1));
        long latest = create(vehicle, today.plusDays(3));
        create(otherVehicle, today.plusDays(5));

        mvc.perform(get(history(vehicle)).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .param("sort", "maintenanceDate,desc"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(latest))
                .andExpect(jsonPath("$.content[1].id").value(first))
                .andExpect(jsonPath("$.content[0].vehicleNumber").value(vehicle.getVehicleNumber()));

        mvc.perform(put(record(first)).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(payload(today.plusDays(2))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maintenanceDate").value(today.plusDays(2).toString()));

        mvc.perform(get(record(first)).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.vendorName").value("Workshop"))
                .andExpect(jsonPath("$.cost").value(125.50))
                .andExpect(jsonPath("$.notes").value("Replaced filter"));

        mvc.perform(delete("/api/vehicles/" + vehicle.getId()).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Remove the vehicle's maintenance records")));

        mvc.perform(delete(record(first)).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNoContent());

        mvc.perform(get(record(first)).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", startsWith("Maintenance could not be loaded.")));
    }

    @Test
    void enforcesAdminAccessAndReturnsConsistentValidationErrors() throws Exception {
        userEmail = "maintenance-" + UUID.randomUUID() + "@example.test";
        users.save(new User(userEmail, passwords.encode(PASSWORD)));
        String userToken = signIn(userEmail);

        mvc.perform(get(history(vehicle))).andExpect(status().isUnauthorized());
        mvc.perform(get(history(vehicle)).header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isForbidden());
        mvc.perform(get(record(1)).header(HttpHeaders.AUTHORIZATION, userToken))
                .andExpect(status().isForbidden());

        mvc.perform(post(history(vehicle)).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(payload(today.minusDays(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.statusCode").value(400))
                .andExpect(jsonPath("$.message").value(
                        "Maintenance creation failed. Maintenance date cannot be in the past."));

        mvc.perform(get(history(vehicle)).header(HttpHeaders.AUTHORIZATION, adminToken).param("sort", "bogus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Maintenance could not be loaded. Cannot sort by 'bogus'."));

        mvc.perform(get("/api/vehicles/999999999/maintenance").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Maintenance could not be loaded. Vehicle 999999999 was not found."));
    }

    @Test
    void startsAndCompletesOrCancelsMaintenanceWithoutOverlappingActiveRecords() throws Exception {
        long active = create(vehicle, today);
        assertVehicleStatus("MAINTENANCE");
        long waiting = create(vehicle, today);

        mvc.perform(get(record(waiting)).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCHEDULED"));

        mvc.perform(delete(record(active)).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", startsWith("Maintenance deletion failed.")));

        mvc.perform(patch(record(active) + "/complete").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        assertVehicleStatus("ACTIVE");

        mvc.perform(patch(record(waiting) + "/cancel").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(patch(record(waiting) + "/complete").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Maintenance update failed. Only IN_PROGRESS records can be completed."));
    }

    @Test
    void schedulerStartsOnlyTheOldestDueRecordForAVehicle() {
        long oldest = saveScheduled(today.minusDays(2));
        long next = saveScheduled(today.minusDays(1));
        long future = saveScheduled(today.plusDays(1));

        scheduler.run();

        assertThat(records.findById(oldest).orElseThrow().getStatus()).isEqualTo(MaintenanceStatus.IN_PROGRESS);
        assertThat(records.findById(next).orElseThrow().getStatus()).isEqualTo(MaintenanceStatus.SCHEDULED);
        assertThat(records.findById(future).orElseThrow().getStatus()).isEqualTo(MaintenanceStatus.SCHEDULED);
        assertVehicleStatus("MAINTENANCE");
    }

    private long saveScheduled(LocalDate date) {
        return records.save(new MaintenanceRecord(
                vehicle, date, MaintenanceType.INSPECTION, BigDecimal.ZERO, null, null)).getId();
    }

    private long create(Vehicle target, LocalDate date) throws Exception {
        var result = mvc.perform(post(history(target)).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(payload(date)))
                .andExpect(status().isCreated()).andReturn();
        return json.readTree(result.getResponse().getContentAsString()).path("id").asLong();
    }

    private String signIn(String email) throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("userEmail", email, "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + json.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
    }

    private String payload(LocalDate date) {
        return json.writeValueAsString(Map.of("maintenanceDate", date.toString(), "type", "OIL_CHANGE",
                "cost", 125.50, "vendorName", "Workshop", "notes", "Replaced filter"));
    }

    private Vehicle saveVehicle() {
        return vehicles.save(new Vehicle("MAINT-" + UUID.randomUUID(), "Brand", "Company", "Model", "CAR", "ACTIVE"));
    }

    private void removeVehicle(Vehicle target) {
        if (target != null) {
            records.deleteAll(records.findByVehicleId(target.getId(), Pageable.unpaged()).getContent());
            vehicles.deleteById(target.getId());
        }
    }

    private void assertVehicleStatus(String expected) {
        assertThat(vehicles.findById(vehicle.getId()).orElseThrow().getStatus()).isEqualTo(expected);
    }

    private static String history(Vehicle target) {
        return "/api/vehicles/" + target.getId() + "/maintenance";
    }

    private static String record(long id) {
        return "/api/maintenance/" + id;
    }
}
