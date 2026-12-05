package com.example.stark_vms_server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.stark_vms_server.entity.auth.User;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.drivers.AssignmentRepository;
import com.example.stark_vms_server.repository.drivers.DriverRepository;
import com.example.stark_vms_server.repository.auth.UserRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.storage.DocumentStorage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.config.location=classpath:/application-test.properties",
        "app.auth.admin-email=driver-it-admin@example.test",
        "app.auth.admin-password=driver-it-test-password"
})
@AutoConfigureMockMvc
class DriverManagementIT {

    private static final String ADMIN = "driver-it-admin@example.test";
    private static final String PASSWORD = "driver-it-test-password";
    private static final String DRIVERS = "/api/drivers";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private AssignmentRepository assignments;
    @Autowired private DriverRepository drivers;
    @Autowired private VehicleRepository vehicles;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder passwords;
    @MockitoBean private DocumentStorage storage;
    @LocalServerPort private int port;

    private final List<Long> driverIds = new ArrayList<>();
    private final List<Long> vehicleIds = new ArrayList<>();
    private String adminToken;
    private String ordinaryEmail;

    @BeforeEach
    void signInAdmin() throws Exception {
        adminToken = signIn(ADMIN);
    }

    @AfterEach
    void cleanUp() {
        for (long id : vehicleIds) {
            assignments.deleteAll(assignments.findByVehicleId(id, Pageable.unpaged()).getContent());
            vehicles.deleteById(id);
        }
        drivers.deleteAllById(driverIds);
        if (ordinaryEmail != null) {
            users.deleteById(ordinaryEmail);
        }
    }

    @Test
    void createsUpdatesSearchesAndDeletesDriversWithAdminAccess() throws Exception {
        ordinaryEmail = "driver-" + UUID.randomUUID() + "@example.test";
        users.save(new User(ordinaryEmail, passwords.encode(PASSWORD)));

        mvc.perform(get(DRIVERS)).andExpect(status().isUnauthorized());
        mvc.perform(get(DRIVERS).header(HttpHeaders.AUTHORIZATION, signIn(ordinaryEmail)))
                .andExpect(status().isForbidden());

        String license = UUID.randomUUID().toString();
        long driver = create("First Driver", license);

        mvc.perform(post(DRIVERS).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(driverPayload("Duplicate", " " + license.toUpperCase())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("Driver creation failed.")));

        mvc.perform(put(DRIVERS + "/" + driver).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(driverPayload("Updated Driver", license)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Updated Driver"));

        mvc.perform(get(DRIVERS).header(HttpHeaders.AUTHORIZATION, adminToken).param("q", license))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(driver));

        mvc.perform(get(DRIVERS).header(HttpHeaders.AUTHORIZATION, adminToken).param("sort", "unknown"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("Driver data could not be loaded.")));

        mvc.perform(delete(DRIVERS + "/" + driver).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNoContent());
        mvc.perform(get(DRIVERS + "/" + driver).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void changesAssignmentsPreservesHistoryAndProtectsActiveDriver() throws Exception {
        long first = create("First Driver", UUID.randomUUID().toString());
        long next = create("Next Driver", UUID.randomUUID().toString());
        long vehicle = saveVehicle();
        long otherVehicle = saveVehicle();
        String path = "/api/vehicles/" + vehicle;

        assign(vehicle, first, 200);
        mvc.perform(get(DRIVERS + "/assignment-options/drivers").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .param("q", "First Driver"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get(DRIVERS + "/assignment-options/drivers").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .param("q", "next driver"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(next));
        mvc.perform(get(DRIVERS + "/assignment-options/vehicles").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .param("q", vehicles.findById(vehicle).orElseThrow().getVehicleNumber()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get(DRIVERS + "/assignment-options/vehicles").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .param("q", vehicles.findById(otherVehicle).orElseThrow().getVehicleNumber()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(otherVehicle));
        mvc.perform(put(path + "/driver").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("driverId", next, "requireUnassignedVehicle", true))))
                .andExpect(status().isConflict());

        assign(otherVehicle, first, 409);
        mvc.perform(patch(DRIVERS + "/" + first + "/status").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isConflict());

        assign(vehicle, next, 200);
        mvc.perform(get(path + "/driver").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.driverId").value(next));
        mvc.perform(get(DRIVERS + "/" + next).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currentVehicleId").value(vehicle));
        mvc.perform(get(path + "/drivers").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].driverId").value(next))
                .andExpect(jsonPath("$.content[0].assignedBy").value(ADMIN))
                .andExpect(jsonPath("$.content[1].unassignedAt").isNotEmpty());

        mvc.perform(delete(path + "/driver").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNoContent());
        mvc.perform(get(path + "/driver").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNoContent());
        mvc.perform(delete(path + "/driver").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Driver unassignment failed.")));
        mvc.perform(delete(path).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("assignment history")));
        mvc.perform(get(DRIVERS + "/" + next + "/assignments").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].unassignedAt").isNotEmpty());
    }

    @Test
    void uploadsAndDownloadsPrivateDriverPhoto() throws Exception {
        long driver = create("Photo Driver", UUID.randomUUID().toString());
        String path = DRIVERS + "/" + driver + "/files/PHOTO";
        when(storage.uploadValidated(anyString(), any(), any())).thenAnswer(call ->
                new DocumentStorage.StoredFile(call.getArgument(0), "image/png", 1));
        when(storage.signedDownloadUrl(anyString(), anyString()))
                .thenReturn(URI.create("https://storage.example.test/signed"));
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_BYTE_GRAY);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        var file = new MockMultipartFile("file", "photo.png", "image/png", bytes.toByteArray());

        var uploaded = mvc.perform(multipart(HttpMethod.PUT, path).file(file).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.photoPath").isNotEmpty()).andReturn();
        String key = json.readTree(uploaded.getResponse().getContentAsString()).path("photoPath").asString();
        mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.url").value("https://storage.example.test/signed"));
        verify(storage).signedDownloadUrl(key, "photo.png");
        mvc.perform(delete(DRIVERS + "/" + driver).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isNoContent());
        verify(storage).delete(key);
    }

    @Test
    void returnsDriverEnvelopeForRealMultipartSizeRejection() throws Exception {
        long driver = create("Upload Driver", UUID.randomUUID().toString());
        String path = DRIVERS + "/" + driver + "/files/LICENSE_DOCUMENT";
        assertMultipartTooLarge(path, new byte[5 * 1024 * 1024 + 1]);
        assertMultipartTooLarge(path, new byte[4 * 1024 * 1024], new byte[3 * 1024 * 1024]);
    }

    private void assertMultipartTooLarge(String path, byte[]... files) throws Exception {
        String boundary = "driver-test-boundary";
        var body = new ByteArrayOutputStream();
        for (byte[] file : files) {
            body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"license.pdf\""
                    + "\r\nContent-Type: application/pdf\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            body.write(file);
            body.write("\r\n".getBytes(StandardCharsets.US_ASCII));
        }
        body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();

        var result = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (var responseBody = result.body()) {
            assertThat(result.statusCode()).isEqualTo(413);
            var response = json.readTree(responseBody);
            assertThat(response.path("statusCode").asInt()).isEqualTo(413);
            assertThat(response.path("message").asString()).startsWith("Driver update failed.");
        }
    }

    private void assign(long vehicleId, long driverId, int expectedStatus) throws Exception {
        mvc.perform(put("/api/vehicles/" + vehicleId + "/driver").header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("driverId", driverId, "note", "Dispatch"))))
                .andExpect(status().is(expectedStatus));
    }

    private long create(String name, String license) throws Exception {
        var result = mvc.perform(post(DRIVERS).header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(driverPayload(name, license)))
                .andExpect(status().isCreated()).andReturn();
        long id = json.readTree(result.getResponse().getContentAsString()).path("id").asLong();
        driverIds.add(id);
        return id;
    }

    private String driverPayload(String name, String license) {
        return json.writeValueAsString(Map.of("fullName", name, "licenseNumber", license,
                "phone", "01234567890", "licenseType", "LIGHT",
                "licenseExpiryDate", LocalDate.now(ZoneId.of("Asia/Dhaka")).plusYears(1).toString()));
    }

    private long saveVehicle() {
        long id = vehicles.save(new Vehicle("DRIVER-" + UUID.randomUUID(), "Brand", "Fleet", "Model", "CAR", "ACTIVE"))
                .getId();
        vehicleIds.add(id);
        return id;
    }

    private String signIn(String email) throws Exception {
        var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("userEmail", email, "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + json.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
    }
}
