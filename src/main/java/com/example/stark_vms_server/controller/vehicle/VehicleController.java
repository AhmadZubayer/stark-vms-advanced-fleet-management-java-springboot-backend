package com.example.stark_vms_server.controller.vehicle;

import com.example.stark_vms_server.dto.SendResponse;
import com.example.stark_vms_server.dto.vehicle.VehicleResponse;
import com.example.stark_vms_server.dto.vehicle.VehicleStatsResponse;
import com.example.stark_vms_server.dto.vehicle.VehicleWriteRequest;
import com.example.stark_vms_server.entity.vehicle.Vehicle;
import com.example.stark_vms_server.service.vehicle.VehicleService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.Arrays;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {
    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @PostMapping
    public ResponseEntity<SendResponse<VehicleResponse>> create(
            @Valid @RequestBody VehicleWriteRequest request) {
        VehicleResponse vehicle = vehicleService.create(request);

        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(vehicle.id())
                .toUri();

        return ResponseEntity.created(location)
                .body(SendResponse.created("Vehicle created successfully.", vehicle));
    }

    @GetMapping("/stats")
    public ResponseEntity<SendResponse<VehicleStatsResponse>> stats() {
        return ResponseEntity.ok(SendResponse.ok(
                "Vehicle statistics loaded successfully.", vehicleService.stats()
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SendResponse<VehicleResponse>> findById(@PathVariable("id") long id) {
        return ResponseEntity.ok(SendResponse.ok(
                "Vehicle loaded successfully.", vehicleService.findById(id)
        ));
    }

    @GetMapping
    public ResponseEntity<SendResponse<PagedModel<VehicleResponse>>> search(
            @RequestParam(name = "q", required = false) @Size(max = 64) String q,
            @RequestParam(name = "status", required = false) String status,
            @PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return ResponseEntity.ok(SendResponse.ok(
                "Vehicles loaded successfully.",
                new PagedModel<>(vehicleService.search(q, parseStatus(status), pageable))
        ));
    }

    @PutMapping("/{id}")
    public ResponseEntity<SendResponse<VehicleResponse>> update(
            @PathVariable("id") long id,
            @Valid @RequestBody VehicleWriteRequest request) {
        return ResponseEntity.ok(SendResponse.ok(
                "Vehicle updated successfully.", vehicleService.update(id, request)
        ));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<SendResponse<Void>> delete(@PathVariable("id") long id) {
        vehicleService.delete(id);

        return ResponseEntity.ok(SendResponse.done("Vehicle deleted successfully."));
    }

    @PutMapping(value = "/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SendResponse<VehicleResponse>> uploadPhoto(
            @PathVariable("id") long id, @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.ok(SendResponse.ok("Vehicle photo saved.", vehicleService.uploadPhoto(id, file)));
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<SendResponse<PhotoLink>> downloadPhoto(@PathVariable("id") long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(SendResponse.ok("Vehicle photo link created.", new PhotoLink(vehicleService.downloadPhoto(id))));
    }

    public record PhotoLink(URI url) {
    }

    private static Vehicle.Status parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }

        try {
            return Vehicle.Status.from(status);
        } catch (IllegalArgumentException unknown) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown status '"
                    + status + "'. Use one of " + Arrays.toString(Vehicle.Status.values()) + ".");
        }
    }
}
