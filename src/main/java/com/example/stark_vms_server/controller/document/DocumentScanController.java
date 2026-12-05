package com.example.stark_vms_server.controller.document;

import com.example.stark_vms_server.dto.document.DocumentScanResponse;
import com.example.stark_vms_server.dto.SendResponse;
import com.example.stark_vms_server.entity.document.VehicleDocument.Type;
import com.example.stark_vms_server.service.document.DocumentFieldExtractor;
import com.example.stark_vms_server.service.document.DocumentTextExtractionService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentScanController {

    private final DocumentTextExtractionService textExtraction;
    private final DocumentFieldExtractor fieldExtractor;

    public DocumentScanController(
            DocumentTextExtractionService textExtraction,
            DocumentFieldExtractor fieldExtractor
    ) {
        this.textExtraction = textExtraction;
        this.fieldExtractor = fieldExtractor;
    }

    @PostMapping(
            value = "/scan",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<SendResponse<DocumentScanResponse>> scan(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) Type type
    ) {
        String text = textExtraction.extractText(file);
        DocumentScanResponse fields = type == null ? fieldExtractor.extract(text) : fieldExtractor.extract(text, type);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(SendResponse.ok(
                        "Document scanned. Review the extracted fields.",
                        fields
                ));
    }
}