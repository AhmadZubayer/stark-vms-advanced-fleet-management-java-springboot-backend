package com.example.stark_vms_server.controller.document;

import com.example.stark_vms_server.dto.SendResponse;
import com.example.stark_vms_server.dto.document.VehicleDocumentResponse;
import com.example.stark_vms_server.dto.document.VehicleDocumentWriteRequest;
import com.example.stark_vms_server.service.document.VehicleDocumentService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/vehicles/{vehicleId}/documents")
public class VehicleDocumentController {

    private final VehicleDocumentService documents;

    public VehicleDocumentController(VehicleDocumentService documents) {
        this.documents = documents;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SendResponse<VehicleDocumentResponse>> submit(
            @PathVariable long vehicleId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) UUID uploadId,
            @Valid @RequestPart("metadata") VehicleDocumentWriteRequest metadata,
            @RequestPart("file") MultipartFile file
    ) {
        var document = documents.submit(vehicleId, jwt.getSubject(), metadata, file, uploadId);
        URI location = URI.create("/api/vehicles/" + vehicleId + "/documents/" + document.id());
        return ResponseEntity.created(location).cacheControl(CacheControl.noStore())
                .body(SendResponse.created("Document saved successfully.", document));
    }

    @GetMapping
    public ResponseEntity<SendResponse<PagedModel<VehicleDocumentResponse>>> list(
            @PathVariable long vehicleId, @AuthenticationPrincipal Jwt jwt,
            @PageableDefault(sort = "id") Pageable pageable
    ) {
        var page = documents.list(vehicleId, jwt.getSubject(), pageable);
        return ok(new PagedModel<>(page));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SendResponse<VehicleDocumentResponse>> get(
            @PathVariable long vehicleId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt
    ) {
        return ok(documents.get(vehicleId, jwt.getSubject(), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SendResponse<VehicleDocumentResponse>> update(
            @PathVariable long vehicleId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
            @RequestParam long version, @Valid @RequestBody VehicleDocumentWriteRequest request
    ) {
        return ok(documents.update(vehicleId, jwt.getSubject(), id, version, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable long vehicleId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt
    ) {
        documents.delete(vehicleId, jwt.getSubject(), id);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<SendResponse<Download>> download(
            @PathVariable long vehicleId, @PathVariable UUID id, @AuthenticationPrincipal Jwt jwt
    ) {
        return ok(new Download(documents.download(vehicleId, jwt.getSubject(), id)));
    }

    private static <T> ResponseEntity<SendResponse<T>> ok(T data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(SendResponse.ok("Document request completed.", data));
    }

    public record Download(URI url) {
    }
}
