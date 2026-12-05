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

import com.example.stark_vms_server.entity.auth.User;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.repository.auth.UserRepository;
import com.example.stark_vms_server.repository.document.VehicleDocumentRepository;
import com.example.stark_vms_server.repository.vehicle.VehicleRepository;
import com.example.stark_vms_server.storage.DocumentStorage;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import com.example.stark_vms_server.entity.document.VehicleDocument;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.Pageable;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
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
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import static org.mockito.Mockito.times;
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
            String uploadId = UUID.randomUUID().toString();
            var result = mvc.perform(multipart(fixture.path()).file(fixture.file()).file(metadata(true))
                            .param("uploadId", uploadId).header("Authorization", ownerToken))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.data.storageKey").doesNotExist())
                    .andReturn();
            var data = json.readTree(result.getResponse().getContentAsString()).path("data");
            UUID id = UUID.fromString(data.path("id").asString());
            long version = data.path("version").asLong();
            String key = documents.findById(id).orElseThrow().getStorageKey();
            String path = fixture.path() + "/" + id;

            mvc.perform(multipart(fixture.path()).file(fixture.file()).file(metadata(true))
                            .param("uploadId", uploadId).header("Authorization", ownerToken))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.data.id").value(id.toString()));
            verify(storage, times(1)).upload(anyString(), any(MultipartFile.class));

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
            for (var status : com.example.stark_vms_server.entity.document.VehicleDocument.Status.values()) {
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
    void retriesAnUploadThatFailedAfterReservation() throws Exception {
        String owner = "retry-" + UUID.randomUUID() + "@example.test";
        users.save(new User(owner, passwords.encode("test-password")));
        var vehicle = vehicles.save(new Vehicle("RETRY-" + UUID.randomUUID(), "Test", "Test", "Test", "CAR", "ACTIVE"));
        var file = pngFile();
        var path = "/api/vehicles/" + vehicle.getId() + "/documents";
        var uploadId = UUID.randomUUID().toString();
        try {
            var token = signIn(owner);
            when(storage.location()).thenReturn(new DocumentStorage.Location("SUPABASE", "vehicle-documents"));
            when(storage.upload(anyString(), any(MultipartFile.class)))
                    .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Storage retry test"))
                    .thenAnswer(call -> new DocumentStorage.StoredFile(call.getArgument(0), "image/png", file.getSize()));
            mvc.perform(multipart(path).file(file).file(metadata(true))
                            .param("uploadId", uploadId).header("Authorization", token))
                    .andExpect(status().isBadGateway());
            mvc.perform(multipart(path).file(file).file(metadata(true))
                            .param("uploadId", uploadId).header("Authorization", token))
                    .andExpect(status().isCreated());
            mvc.perform(get(path).header("Authorization", token))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.page.totalElements").value(1));
            verify(storage, times(2)).upload(anyString(), any(MultipartFile.class));
            verify(storage).delete(anyString());
        } finally {
            for (var status : VehicleDocument.Status.values()) {
                documents.deleteAll(documents.findByVehicleIdAndOwnerUserEmailAndStatus(
                        vehicle.getId(), owner, status, Pageable.unpaged()).getContent());
            }
            vehicles.deleteById(vehicle.getId());
            users.deleteById(owner);
        }
    }

    @Test
    void scansImagesAndBothKindsOfPdf() throws Exception {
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
            String token = signIn(owner);
            assertScan(new MockMultipartFile("file", "scan.png", "image/png", output.toByteArray()), token);
            assertScan(pdfFile(image), token);
            assertScan(pdfFile(null), token);
        } finally {
            image.flush();
            users.deleteById(owner);
        }
    }

    @ParameterizedTest
    @CsvSource({
            "REGISTRATION_CERTIFICATE, Registration Valid Until",
            "TAX_TOKEN, Tax Paid Up To",
            "INSURANCE, Policy Expiry",
            "FITNESS_CERTIFICATE, Fitness Valid Till"
    })
    void suggestsTheExpiryFromRealOcrAndAcceptsFiveMegabytes(String type, String expiryLabel)
            throws Exception {
        String owner = "typed-ocr-" + UUID.randomUUID() + "@example.test";
        users.save(new User(owner, passwords.encode("test-password")));
        var vehicle = vehicles.save(new Vehicle(
                "OCR-" + UUID.randomUUID(), "Test", "Test", "Test", "CAR", "ACTIVE"));
        var image = new BufferedImage(1750, 270, BufferedImage.TYPE_BYTE_GRAY);
        try {
            var graphics = image.createGraphics();
            try {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
                graphics.setColor(Color.BLACK);
                graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 50));
                graphics.drawString("Document Number: DOC-12345", 25, 80);
                graphics.drawString("Issue Date: 02/01/2026", 25, 150);
                graphics.drawString(expiryLabel + ": 04/12/2027", 25, 220);
            } finally {
                graphics.dispose();
            }

            var output = new ByteArrayOutputStream();
            ImageIO.write(image, "png", output);
            String token = signIn(owner);
            var scan = new MockMultipartFile("file", "scan.png", "image/png", output.toByteArray());
            mvc.perform(multipart("/api/documents/scan").file(scan).param("type", type)
                            .header("Authorization", token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.documentNumber").value("DOC-12345"))
                    .andExpect(jsonPath("$.data.issueDate").value("2026-01-02"))
                    .andExpect(jsonPath("$.data.expiryDate").value("2027-12-04"));

            int limit = 5 * 1024 * 1024;
            byte[] sample = pdfFile(null).getBytes();
            int footer = new String(sample, StandardCharsets.ISO_8859_1).lastIndexOf("startxref");
            byte[] padded = new byte[limit];
            Arrays.fill(padded, (byte) '\n');
            System.arraycopy(sample, 0, padded, 0, footer);
            System.arraycopy(sample, footer, padded, limit - (sample.length - footer), sample.length - footer);
            var metadata = new MockMultipartFile("metadata", "metadata.json", "application/json",
                    json.writeValueAsBytes(Map.of("type", type, "confirmed", true, "expiryDate", "2027-12-04")));
            when(storage.location()).thenReturn(new DocumentStorage.Location("SUPABASE", "vehicle-documents"));

            mvc.perform(multipart("/api/vehicles/" + vehicle.getId() + "/documents")
                            .file(new MockMultipartFile("file", "document.pdf", "application/pdf", padded))
                            .file(metadata).header("Authorization", token))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.fileSizeBytes").value(limit))
                    .andExpect(jsonPath("$.data.expiryDate").value("2027-12-04"));
        } finally {
            image.flush();
            for (var status : VehicleDocument.Status.values()) {
                documents.deleteAll(documents.findByVehicleIdAndOwnerUserEmailAndStatus(
                        vehicle.getId(), owner, status, Pageable.unpaged()).getContent());
            }
            vehicles.deleteById(vehicle.getId());
            users.deleteById(owner);
        }
    }

    private void assertScan(MockMultipartFile file, String token) throws Exception {
        mvc.perform(multipart("/api/documents/scan").file(file).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.documentNumber").value("DOC-12345"))
                .andExpect(jsonPath("$.data.expiryDate").value("2027-12-04"));
    }

    private static MockMultipartFile pdfFile(BufferedImage image) throws Exception {
        try (var pdf = new PDDocument()) {
            var page = new PDPage(new PDRectangle(550, 120));
            pdf.addPage(page);
            try (var content = new PDPageContentStream(pdf, page)) {
                if (image == null) {
                    content.beginText();
                    content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 20);
                    content.newLineAtOffset(12, 78);
                    content.showText("Document Number: DOC-12345");
                    content.newLineAtOffset(0, -40);
                    content.showText("Expiry Date: 04/12/2027");
                    content.endText();
                } else {
                    content.drawImage(LosslessFactory.createFromImage(pdf, image), 0, 0, 550, 120);
                }
            }
            var bytes = new ByteArrayOutputStream();
            pdf.save(bytes);
            return new MockMultipartFile("file", "scan.pdf", "application/pdf", bytes.toByteArray());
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
