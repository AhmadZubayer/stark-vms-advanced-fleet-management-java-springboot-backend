package com.example.stark_vms_server.controller.drivers;

import com.example.stark_vms_server.dto.drivers.AssignmentResponse;
import com.example.stark_vms_server.dto.drivers.DriverRequest;
import com.example.stark_vms_server.dto.drivers.DriverResponse;
import com.example.stark_vms_server.dto.drivers.DriverStatusRequest;
import com.example.stark_vms_server.entity.drivers.DriverFileType;
import com.example.stark_vms_server.entity.drivers.DriverStatus;
import com.example.stark_vms_server.service.drivers.assignment.AssignmentService;
import com.example.stark_vms_server.service.drivers.DriverService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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
@RequestMapping("/api/drivers")
public class DriverController {

    private final DriverService service;
    private final AssignmentService assignmentService;

    public DriverController(DriverService service, AssignmentService assignmentService) {
        this.service = service;
        this.assignmentService = assignmentService;
    }

    @PostMapping
    public ResponseEntity<DriverResponse> create(@Valid @RequestBody DriverRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public Page<DriverResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) DriverStatus status,
            @PageableDefault(size = 10, sort = "fullName") Pageable pageable) {
        return service.list(q, status, pageable);
    }

    @GetMapping("/{id}")
    public DriverResponse get(@PathVariable Long id) {
        return service.getById(id);
    }

    @PutMapping("/{id}")
    public DriverResponse update(@PathVariable Long id, @Valid @RequestBody DriverRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public DriverResponse status(@PathVariable Long id, @Valid @RequestBody DriverStatusRequest request) {
        return service.changeStatus(id, request.status());
    }

    @PutMapping(value = "/{id}/files/{type}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DriverResponse upload(@PathVariable Long id,
                                 @PathVariable DriverFileType type,
                                 @RequestPart("file") MultipartFile file) {
        return service.uploadFile(id, type, file);
    }

    @GetMapping("/{id}/files/{type}")
    public ResponseEntity<Map<String, URI>> download(@PathVariable Long id, @PathVariable DriverFileType type) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("url", service.downloadFile(id, type)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/assignments")
    public Page<AssignmentResponse> history(
            @PathVariable Long id,
            @PageableDefault(size = 10, sort = "assignedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return assignmentService.driverHistory(id, pageable);
    }
}