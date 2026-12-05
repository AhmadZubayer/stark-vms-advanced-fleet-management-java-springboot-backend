package com.example.stark_vms_server.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.stark_vms_server.config.StorageConfig;
import com.example.stark_vms_server.config.StorageProperties;
import com.example.stark_vms_server.service.document.DocumentFileValidator;
import java.net.SocketTimeoutException;
import java.net.URI;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class SupabaseStorageAdapterTest {

    private static final String OBJECT_KEY = "123e4567-e89b-12d3-a456-426614174000.pdf";
    private static final String OBJECT_URL =
            "https://storage.example.test/storage/v1/object/vehicle-documents/" + OBJECT_KEY;

    private MockRestServiceServer server;
    private DocumentFileValidator validator;
    private DocumentStorage storage;
    private MockMultipartFile file;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties(
                URI.create("https://storage.example.test"),
                "test-secret-value", "vehicle-documents", 15
        );
        RestClient.Builder builder = new StorageConfig()
                .supabaseStorageClient(properties).mutate();
        server = MockRestServiceServer.bindTo(builder).build();
        validator = mock(DocumentFileValidator.class);
        storage = new SupabaseStorageAdapter(builder.build(), properties, validator);
        file = new MockMultipartFile(
                "file", "document.pdf", "application/octet-stream", new byte[]{1, 2, 3}
        );
        when(validator.validate(file)).thenReturn(DocumentFileValidator.DocumentFormat.PDF);
    }

    @Test
    void signsTheRequestedObjectForOneMinuteAndEncodesItsFilename() {
        String path = "/object/sign/vehicle-documents/" + OBJECT_KEY + "?token=test.token";
        server.expect(requestTo(OBJECT_URL.replace("/object/", "/object/sign/")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"expiresIn\":60}"))
                .andRespond(withSuccess("{\"signedURL\":\"" + path + "\"}", MediaType.APPLICATION_JSON));

        assertEquals("https://storage.example.test/storage/v1" + path + "&download=car%20%26%20truck.pdf",
                storage.signedDownloadUrl(OBJECT_KEY, "car & truck.pdf").toASCIIString());
        server.verify();
    }

    @Test
    void adaptsValidatedUploadToSupabaseAndReturnsProviderIndependentMetadata() {
        server.expect(requestTo(OBJECT_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("apikey", "test-secret-value"))
                .andExpect(header("x-upsert", "false"))
                .andExpect(header("Content-Length", "3"))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(new byte[]{1, 2, 3}))
                .andRespond(withSuccess());

        assertEquals(
                new DocumentStorage.StoredFile(OBJECT_KEY, "application/pdf", 3),
                storage.upload(OBJECT_KEY, file)
        );
        server.verify();
    }

    @Test
    void rejectsInvalidKeysBeforeValidationOrNetworkAccess() {
        assertThrows(IllegalArgumentException.class, () -> storage.upload(null, file));
        assertThrows(IllegalArgumentException.class, () -> storage.upload("../document.pdf", file));
        verifyNoInteractions(validator);
        server.verify();
    }

    @Test
    void rejectsKeyExtensionsThatDifferFromValidatedContent() {
        String pngKey = OBJECT_KEY.replace(".pdf", ".png");
        assertThrows(IllegalArgumentException.class, () -> storage.upload(pngKey, file));
        server.verify();
    }

    @Test
    void preservesFileValidationFailures() {
        when(validator.validate(file)).thenThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Invalid document."
        ));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.upload(OBJECT_KEY, file)
        );

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        server.verify();
    }

    @Test
    void convertsUpstreamErrorsWithoutExposingTheirResponseBody() {
        server.expect(requestTo(OBJECT_URL)).andRespond(
                withStatus(HttpStatus.UNAUTHORIZED)
                        .contentType(MediaType.TEXT_PLAIN)
                        .body("private-upstream-details")
        );

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.upload(OBJECT_KEY, file)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        assertFalse(error.toString().contains("private-upstream-details"));
        server.verify();
    }

    @Test
    void convertsConnectionTimeoutsToServiceUnavailable() {
        server.expect(requestTo(OBJECT_URL))
                .andRespond(withException(new SocketTimeoutException("test timeout")));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.upload(OBJECT_KEY, file)
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        server.verify();
    }

    @Test
    void treatsRedirectsAsFailedUploads() {
        server.expect(requestTo(OBJECT_URL)).andRespond(withStatus(HttpStatus.FOUND));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.upload(OBJECT_KEY, file)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        server.verify();
    }

    @Test
    void doesNotRetryWhenTheObjectAlreadyExists() {
        server.expect(requestTo(OBJECT_URL))
                .andExpect(header("x-upsert", "false"))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.upload(OBJECT_KEY, file)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        server.verify();
    }
    @Test
    void deletesOnlyTheRequestedObjectInTheConfiguredBucket() {
        server.expect(requestTo("https://storage.example.test/storage/v1/object/vehicle-documents"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("apikey", "test-secret-value"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"prefixes\":[\"" + OBJECT_KEY + "\"]}"))
                .andRespond(withSuccess("[{\"name\":\"" + OBJECT_KEY + "\"}]", MediaType.APPLICATION_JSON));

        storage.delete(OBJECT_KEY);

        verifyNoInteractions(validator);
        server.verify();
    }

    @Test
    void treatsAnAlreadyMissingObjectAsDeleted() {
        server.expect(requestTo("https://storage.example.test/storage/v1/object/vehicle-documents"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        storage.delete(OBJECT_KEY);

        server.verify();
    }

    @Test
    void allowsRepeatedDeletionOfTheSameObject() {
        String url = "https://storage.example.test/storage/v1/object/vehicle-documents";
        server.expect(requestTo(url)).andRespond(withSuccess(
                "[{\"name\":\"" + OBJECT_KEY + "\"}]", MediaType.APPLICATION_JSON
        ));
        server.expect(requestTo(url)).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        storage.delete(OBJECT_KEY);
        storage.delete(OBJECT_KEY);

        server.verify();
    }

    @Test
    void rejectsInvalidDeletionKeysBeforeNetworkAccess() {
        assertThrows(IllegalArgumentException.class, () -> storage.delete(null));
        assertThrows(IllegalArgumentException.class, () -> storage.delete("../document.pdf"));

        verifyNoInteractions(validator);
        server.verify();
    }

    @Test
    void allowsRetryAfterAnUncertainDeletionTimeout() {
        String url = "https://storage.example.test/storage/v1/object/vehicle-documents";
        server.expect(requestTo(url)).andRespond(withException(new SocketTimeoutException("test timeout")));
        server.expect(requestTo(url)).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.delete(OBJECT_KEY)
        );
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());

        storage.delete(OBJECT_KEY);

        server.verify();
    }

    @Test
    void preservesMissingBucketFailuresInsteadOfTreatingThemAsMissingObjects() {
        server.expect(requestTo("https://storage.example.test/storage/v1/object/vehicle-documents"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.delete(OBJECT_KEY)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        server.verify();
    }

    @Test
    void doesNotExposeUpstreamDeletionErrors() {
        server.expect(requestTo("https://storage.example.test/storage/v1/object/vehicle-documents"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.TEXT_PLAIN).body("private-deletion-details"));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.delete(OBJECT_KEY)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        assertEquals("Document storage could not complete the deletion.", error.getReason());
        assertFalse(error.toString().contains("private-deletion-details"));
        server.verify();
    }

    @Test
    void treatsDeletionRedirectsAsFailures() {
        server.expect(requestTo("https://storage.example.test/storage/v1/object/vehicle-documents"))
                .andRespond(withStatus(HttpStatus.FOUND));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> storage.delete(OBJECT_KEY)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
        server.verify();
    }

}
