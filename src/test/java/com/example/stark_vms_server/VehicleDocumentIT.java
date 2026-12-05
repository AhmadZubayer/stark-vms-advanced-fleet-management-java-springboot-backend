package com.example.stark_vms_server;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.stark_vms_server.entity.User;
import com.example.stark_vms_server.entity.Vehicle;
import com.example.stark_vms_server.repository.UserRepository;
import com.example.stark_vms_server.repository.VehicleDocumentRepository;
import com.example.stark_vms_server.repository.VehicleRepository;
import com.example.stark_vms_server.storage.DocumentStorage;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "spring.config.location=classpath:/application-test.properties")
@AutoConfigureMockMvc
class VehicleDocumentIT {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private VehicleRepository vehicles;
    @Autowired private VehicleDocumentRepository documents;
    @Autowired private PasswordEncoder passwords;

    @MockitoBean private DocumentStorage storage;

    @Test
    void confirmsAnUploadAndRestrictsMetadataAndFileAccessToItsOwner() throws Exception {
        String owner = "owner-" + UUID.randomUUID() + "@example.test";
        String other = "other-" + UUID.randomUUID() + "@example.test";
        users.save(new User(owner, passwords.encode("test-password")));
        users.save(new User(other, passwords.encode("test-password")));
        var vehicle = vehicles.save(new Vehicle(
                "DOC-" + UUID.randomUUID(), "Test", "Test", "Test", "CAR", "ACTIVE"
        ));
        VehicleDocumentFixture fixture = new VehicleDocumentFixture(
                "/api/vehicles/" + vehicle.getId() + "/documents",
                pngFile()
        );

        try {
            String ownerToken = signIn(owner);
            String otherToken = signIn(other);
            mvc.perform(get(fixture.path())).andExpect(status().isUnauthorized());
            mvc.perform(multipart("/api/documents/scan").file(fixture.file()))
                    .andExpect(status().isUnauthorized());
            mvc.perform(multipart(fixture.path()).file(fixture.file()).file(metadata(false))
                            .header("Authorization", ownerToken))
                    .andExpect(status().isBadRequest());

            when(storage.location()).thenReturn(new DocumentStorage.Location("SUPABASE", "vehicle-documents"));
            when(storage.upload(anyString(), any(MultipartFile.class))).thenAnswer(call ->
                    new DocumentStorage.StoredFile(call.getArgument(0), "image/png", fixture.file().getSize()));
            var result = mvc.perform(multipart(fixture.path()).file(fixture.file()).file(metadata(true))
                            .header("Authorization", ownerToken))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.data.storageKey").doesNotExist())
                    .andReturn();
            var data = json.readTree(result.getResponse().getContentAsString()).path("data");
            UUID id = UUID.fromString(data.path("id").asString());
            long version = data.path("version").asLong();
            String key = documents.findById(id).orElseThrow().getStorageKey();
            String path = fixture.path() + "/" + id;

            mvc.perform(get(fixture.path()).header("Authorization", ownerToken))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].id").value(id.toString()));
            mvc.perform(get(path).header("Authorization", otherToken)).andExpect(status().isNotFound());
            mvc.perform(get(path + "/download").header("Authorization", otherToken)).andExpect(status().isNotFound());
            mvc.perform(delete(path).header("Authorization", otherToken)).andExpect(status().isNotFound());

            when(storage.signedDownloadUrl(eq(key), eq("scan.png")))
                    .thenReturn(URI.create("https://storage.example.test/signed-file"));
            mvc.perform(get(path + "/download").header("Authorization", ownerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.url").value("https://storage.example.test/signed-file"));

            String edit = """
                    {"type":"INSURANCE","documentNumber":"POLICY-1","confirmed":true}
                    """;
            mvc.perform(put(path).header("Authorization", ownerToken)
                            .param("version", Long.toString(version)).contentType(MediaType.APPLICATION_JSON).content(edit))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.documentNumber").value("POLICY-1"));
            mvc.perform(put(path).header("Authorization", ownerToken)
                            .param("version", Long.toString(version)).contentType(MediaType.APPLICATION_JSON).content(edit))
                    .andExpect(status().isConflict());
            mvc.perform(delete(path).header("Authorization", ownerToken)).andExpect(status().isNoContent());
            mvc.perform(get(path).header("Authorization", ownerToken)).andExpect(status().isNotFound());
            verify(storage).delete(key);
        } finally {
            for (var status : com.example.stark_vms_server.entity.VehicleDocument.Status.values()) {
                documents.deleteAll(documents.findByVehicleIdAndOwnerUserEmailAndStatus(
                        vehicle.getId(), owner, status, org.springframework.data.domain.Pageable.unpaged()
                ).getContent());
            }
            vehicles.deleteById(vehicle.getId());
            users.deleteById(owner);
            users.deleteById(other);
        }
    }

    @Test
    void scansAnUploadedImageUsingTheRealTesseractProcess() throws Exception {
        String owner = "ocr-" + UUID.randomUUID() + "@example.test";
        BufferedImage image = new BufferedImage(1100, 240, BufferedImage.TYPE_BYTE_GRAY);
        var graphics = image.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
            graphics.setColor(Color.BLACK);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 48));
            graphics.drawString("Document Number: DOC-12345", 25, 80);
            graphics.drawString("Expiry Date: 04/12/2027", 25, 160);
        } finally {
            graphics.dispose();
        }

        users.save(new User(owner, passwords.encode("test-password")));
        try {
            var output = new ByteArrayOutputStream();
            ImageIO.write(image, "png", output);
            var file = new MockMultipartFile("file", "scan.png", "image/png", output.toByteArray());
            mvc.perform(multipart("/api/documents/scan").file(file).header("Authorization", signIn(owner)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.documentNumber").value("DOC-12345"))
                    .andExpect(jsonPath("$.data.expiryDate").value("2027-12-04"));
        } finally {
            image.flush();
            users.deleteById(owner);
        }
    }

    private String signIn(String email) throws Exception {
        var result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of(
                                "userEmail", email, "password", "test-password"))))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + json.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
    }

    private static MockMultipartFile pngFile() throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_BYTE_GRAY), "png", output);
        return new MockMultipartFile("file", "scan.png", "image/png", output.toByteArray());
    }

    private static MockMultipartFile metadata(boolean confirmed) {
        return new MockMultipartFile("metadata", "metadata.json", "application/json",
                ("{\"type\":\"INSURANCE\",\"confirmed\":" + confirmed + "}")
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private record VehicleDocumentFixture(String path, MockMultipartFile file) {
    }
}
