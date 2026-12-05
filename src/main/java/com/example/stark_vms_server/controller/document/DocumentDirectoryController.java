package com.example.stark_vms_server.controller.document;

import com.example.stark_vms_server.dto.SendResponse;
import com.example.stark_vms_server.dto.document.DocumentDirectoryItem;
import com.example.stark_vms_server.dto.document.DocumentExpiry;
import com.example.stark_vms_server.entity.document.VehicleDocument;
import com.example.stark_vms_server.service.document.DocumentDirectoryService;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
public class DocumentDirectoryController {
    private final DocumentDirectoryService documents;

    public DocumentDirectoryController(DocumentDirectoryService documents) {
        this.documents = documents;
    }

    @GetMapping
    public ResponseEntity<SendResponse<PagedModel<DocumentDirectoryItem>>> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @Size(max = 64) String q,
            @RequestParam(required = false) VehicleDocument.Type type,
            @RequestParam(required = false) DocumentExpiry expiry,
            @RequestParam(defaultValue = "false") boolean attention,
            @PageableDefault(size = 20, sort = "expiryDate") Pageable pageable) {
        var page = new PagedModel<>(documents.list(jwt.getSubject(), q, type, expiry, attention, pageable));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(SendResponse.ok("Documents loaded successfully.", page));
    }
}
