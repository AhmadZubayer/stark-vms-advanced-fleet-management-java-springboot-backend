package com.example.stark_vms_server.controller.drivers;

import com.example.stark_vms_server.dto.drivers.AssignDriverRequest;
import com.example.stark_vms_server.dto.drivers.AssignmentResponse;
import com.example.stark_vms_server.service.drivers.assignment.AssignmentService;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vehicles/{vehicleId}")
public class DriverAssignmentController {

    private final AssignmentService service;

    public DriverAssignmentController(AssignmentService service) {
        this.service = service;
    }

    @PutMapping("/driver")
    public AssignmentResponse assign(@PathVariable Long vehicleId,
                                     @Valid @RequestBody AssignDriverRequest request,
                                     Authentication auth) {
        return service.assign(vehicleId, request, auth.getName());
    }

    @GetMapping("/driver")
    public ResponseEntity<AssignmentResponse> current(@PathVariable Long vehicleId) {
        return service.current(vehicleId).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @DeleteMapping("/driver")
    public ResponseEntity<Void> unassign(@PathVariable Long vehicleId) {
        service.unassign(vehicleId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/drivers")
    public Page<AssignmentResponse> history(
            @PathVariable Long vehicleId,
            @PageableDefault(size = 10, sort = "assignedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.vehicleHistory(vehicleId, pageable);
    }
}