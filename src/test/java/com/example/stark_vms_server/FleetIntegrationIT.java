package com.example.stark_vms_server;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.stark_vms_server.dto.document.DocumentExpiry;
import com.example.stark_vms_server.entity.auth.User;
import com.example.stark_vms_server.entity.document.VehicleDocument;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.auth.UserRepository;
import com.example.stark_vms_server.repository.document.VehicleDocumentRepository;
import com.example.stark_vms_server.repository.maintenance.MaintenanceRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.storage.DocumentStorage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.config.location=classpath:/application-test.properties",
        "app.auth.admin-email=fleet-it@example.test",
        "app.auth.admin-password=fleet-it-password"
})
@AutoConfigureMockMvc
class FleetIntegrationIT {
    private static final String ADMIN = "fleet-it@example.test";
    private static final String PASSWORD = "fleet-it-password";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private VehicleRepository vehicles;
    @Autowired private VehicleDocumentRepository documents;
    @Autowired private MaintenanceRepository maintenance;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder passwords;
    @MockitoBean private DocumentStorage storage;

    @Test
    void filtersFleetDocumentsByExpiryAndOwnerAndSummarizesHistoricalMaintenance() throws Exception {
        String other = "fleet-" + UUID.randomUUID() + "@example.test";
        users.save(new User(other, passwords.encode(PASSWORD)));
        Vehicle vehicle = vehicles.save(new Vehicle("FLEET-" + UUID.randomUUID(), "Brand", "Company", "Model", "CAR", "ACTIVE"));
        long id = vehicle.getId();
        String admin = login(ADMIN);
        String ordinary = login(other);
        LocalDate today = DocumentExpiry.today();

        when(storage.location()).thenReturn(new DocumentStorage.Location("SUPABASE", "vehicle-documents"));
        when(storage.upload(anyString(), any(MultipartFile.class))).thenAnswer(call ->
                new DocumentStorage.StoredFile(call.getArgument(0), "image/png", 1));

        try {
            upload(id, admin, "OTHER", "OTHER-1", today.minusDays(1));
            upload(id, admin, "INSURANCE", "INS-1", today.plusDays(30));
            upload(id, ordinary, "TAX_TOKEN", "PRIVATE-1", today.minusDays(1));

            mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, admin)
                            .param("q", vehicle.getVehicleNumber()).param("expiry", "EXPIRED")
                            .param("type", "OTHER").param("sort", "expiryDate,asc"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.page.totalElements").value(1))
                    .andExpect(jsonPath("$.data.content[0].vehicleNumber").value(vehicle.getVehicleNumber()))
                    .andExpect(jsonPath("$.data.content[0].document.documentNumber").value("OTHER-1"))
                    .andExpect(jsonPath("$.data.content[0].expiryStatus").value("EXPIRED"));

            mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, admin)
                            .param("attention", "true").param("q", vehicle.getVehicleNumber()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.page.totalElements").value(2))
                    .andExpect(jsonPath("$.data.content[1].expiryStatus").value("EXPIRING_SOON"));

            mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, ordinary).param("q", "OTHER-1"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.page.totalElements").value(0));
            mvc.perform(get("/api/documents").header(HttpHeaders.AUTHORIZATION, admin).param("sort", "invalid"))
                    .andExpect(status().isBadRequest());

            String record = json.writeValueAsString(Map.of("maintenanceDate", today.minusDays(5).toString(),
                    "type", "GENERAL_SERVICE", "cost", 125.25, "vendorName", "Fleet Workshop", "notes", "Service completed"));
            mvc.perform(post("/api/vehicles/" + id + "/maintenance/completed")
                            .header(HttpHeaders.AUTHORIZATION, ordinary).contentType(MediaType.APPLICATION_JSON).content(record))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/vehicles/" + id + "/maintenance/completed")
                            .header(HttpHeaders.AUTHORIZATION, admin).contentType(MediaType.APPLICATION_JSON).content(record))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("COMPLETED"));
            mvc.perform(get("/api/maintenance").header(HttpHeaders.AUTHORIZATION, admin)
                            .param("q", vehicle.getVehicleNumber()).param("status", "COMPLETED"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].cost").value(125.25));

            mvc.perform(get("/api/dashboard").header(HttpHeaders.AUTHORIZATION, admin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.vehicles.byStatus.ACTIVE").isNumber())
                    .andExpect(jsonPath("$.data.documents.total").value(2))
                    .andExpect(jsonPath("$.data.documents.expired").value(1))
                    .andExpect(jsonPath("$.data.documents.expiringSoon").value(1))
                    .andExpect(jsonPath("$.data.maintenance.byStatus.COMPLETED").isNumber());

            mvc.perform(options("/api/maintenance/1/complete")
                            .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("PATCH")));
        } finally {
            for (String owner : new String[]{ADMIN, other}) {
                documents.deleteAll(documents.findByVehicleIdAndOwnerUserEmailAndStatus(
                        id, owner, VehicleDocument.Status.ACTIVE, Pageable.unpaged()).getContent());
            }
            maintenance.deleteAll(maintenance.findByVehicleId(id, Pageable.unpaged()).getContent());
            vehicles.deleteById(id);
            users.deleteById(other);
        }
    }

    private void upload(long vehicle, String token, String type, String number, LocalDate expiry) throws Exception {
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_BYTE_GRAY);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        var file = new MockMultipartFile("file", "test.png", "image/png", bytes.toByteArray());
        var metadata = new MockMultipartFile("metadata", "metadata.json", "application/json",
                json.writeValueAsString(Map.of("type", type, "documentNumber", number,
                        "expiryDate", expiry.toString(), "confirmed", true)).getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/vehicles/" + vehicle + "/documents").file(file).file(metadata)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isCreated());
    }

    private String login(String email) throws Exception {
        var response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("userEmail", email, "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + json.readTree(response.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
    }
}
