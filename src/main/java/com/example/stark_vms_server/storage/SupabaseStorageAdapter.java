package com.example.stark_vms_server.storage;

import com.example.stark_vms_server.config.StorageProperties;
import com.example.stark_vms_server.service.document.DocumentFileValidator;
import java.io.IOException;
import java.net.URI;
import org.springframework.web.util.UriComponentsBuilder;
import java.util.List;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

public final class SupabaseStorageAdapter implements DocumentStorage {

    private static final Logger log =
            LoggerFactory.getLogger(SupabaseStorageAdapter.class);

    private static final Pattern OBJECT_KEY = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                    + "[0-9a-f]{4}-[0-9a-f]{12}\\.(pdf|jpg|png|webp)"
    );

    private final RestClient client;
    private final StorageProperties properties;
    private final DocumentFileValidator validator;

    public SupabaseStorageAdapter(
            RestClient client,
            StorageProperties properties,
            DocumentFileValidator validator
    ) {
        this.client = client;
        this.properties = properties;
        this.validator = validator;
    }

    @Override
    public StoredFile upload(String objectKey, MultipartFile file) {
        checkObjectKey(objectKey);

        DocumentFileValidator.DocumentFormat format = validator.validate(file);
        MediaType contentType = switch (format) {
            case PDF -> MediaType.APPLICATION_PDF;
            case JPEG -> MediaType.IMAGE_JPEG;
            case PNG -> MediaType.IMAGE_PNG;
        };
        return uploadValidated(objectKey, contentType, readContent(file));
    }

    @Override
    public StoredFile uploadValidated(String objectKey, MediaType contentType, byte[] content) {
        checkObjectKey(objectKey);
        String expectedExtension = switch (contentType.toString()) {
            case "application/pdf" -> ".pdf";
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> throw new IllegalArgumentException("Unsupported storage content type.");
        };
        if (!objectKey.endsWith(expectedExtension)) {
            throw new IllegalArgumentException("Storage key extension does not match the content type.");
        }
        try {
            ResponseEntity<Void> response = client.post()
                    .uri(builder -> builder.pathSegment(
                            "storage", "v1", "object",
                            properties.bucket(), objectKey
                    ).build())
                    .contentType(contentType)
                    .contentLength(content.length)
                    .header("x-upsert", "false")
                    .body(content)
                    .retrieve()
                    .toBodilessEntity();

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw storageFailure("upload");
            }

            return new StoredFile(objectKey, contentType.toString(), content.length);
        } catch (RestClientResponseException exception) {
            log.warn("Storage upload returned HTTP {}", exception.getStatusCode().value());
            throw storageFailure("upload");
        } catch (ResourceAccessException exception) {
            log.warn("Storage upload could not reach Supabase");
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Document storage is temporarily unavailable."
            );
        } catch (RestClientException exception) {
            log.warn("Storage upload failed in the HTTP client");
            throw storageFailure("upload");
        }
    }

    @Override
    public void delete(String objectKey) {
        checkObjectKey(objectKey);

        try {
            ResponseEntity<Void> response = client.method(HttpMethod.DELETE)
                    .uri(builder -> builder.pathSegment(
                            "storage", "v1", "object", properties.bucket()
                    ).build())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new DeleteObjectsRequest(List.of(objectKey)))
                    .retrieve()
                    .toBodilessEntity();

            if (!response.getStatusCode().is2xxSuccessful()) {
                throw storageFailure("deletion");
            }
        } catch (RestClientResponseException exception) {
            log.warn("Storage deletion returned HTTP {}", exception.getStatusCode().value());
            throw storageFailure("deletion");
        } catch (ResourceAccessException exception) {
            log.warn("Storage deletion could not reach Supabase");
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Document storage is temporarily unavailable."
            );
        } catch (RestClientException exception) {
            log.warn("Storage deletion failed in the HTTP client");
            throw storageFailure("deletion");
        }
    }

    @Override
    public Location location() {
        return new Location("SUPABASE", properties.bucket());
    }

    @Override
    public URI signedDownloadUrl(String objectKey, String filename) {
        checkObjectKey(objectKey);
        try {
            var result = client.post()
                    .uri(builder -> builder.pathSegment("storage", "v1", "object", "sign",
                            properties.bucket(), objectKey).build())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new SignedUrlRequest(60))
                    .retrieve().body(SignedUrlResponse.class);
            if (result == null || result.signedURL() == null) {
                throw storageFailure("download");
            }
            URI signedPath = URI.create(result.signedURL());
            URI expected = UriComponentsBuilder.fromPath("/object/sign")
                    .pathSegment(properties.bucket(), objectKey).build().encode().toUri();
            if (signedPath.isAbsolute() || signedPath.getRawAuthority() != null
                    || signedPath.getRawFragment() != null
                    || !expected.getPath().equals(signedPath.getPath())
                    || signedPath.getRawQuery() == null
                    || !signedPath.getRawQuery().matches("token=[A-Za-z0-9._-]+")) {
                throw storageFailure("download");
            }

            URI download = UriComponentsBuilder.fromUri(properties.baseUrl())
                    .replacePath("/storage/v1" + signedPath.getRawPath())
                    .replaceQuery(signedPath.getRawQuery())
                    .queryParam("download", "{filename}")
                    .encode().buildAndExpand(filename).toUri();
            return download;
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Document storage is temporarily unavailable.");
        } catch (RestClientException | IllegalArgumentException exception) {
            log.warn("Storage could not sign the document download");
            throw storageFailure("download");
        }
    }

    private record SignedUrlRequest(int expiresIn) {
    }

    private record SignedUrlResponse(String signedURL) {
    }

    private void checkObjectKey(String objectKey) {
        if (objectKey == null || !OBJECT_KEY.matcher(objectKey).matches()) {
            throw new IllegalArgumentException(
                    "Storage keys must contain a UUID and supported extension."
            );
        }
    }

    private byte[] readContent(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "The uploaded file could not be read.",
                    exception
            );
        }
    }

    private ResponseStatusException storageFailure(String operation) {
        return new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Document storage could not complete the " + operation + "."
        );
    }
    private record DeleteObjectsRequest(List<String> prefixes) {
    }
}
