package com.example.stark_vms_server.service.drivers.assignment;

import com.example.stark_vms_server.dto.drivers.AssignDriverRequest;
import com.example.stark_vms_server.dto.drivers.AssignmentResponse;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AssignmentService {
    AssignmentResponse assign(Long vehicleId, AssignDriverRequest request, String username);
    void unassign(Long vehicleId);
    Optional<AssignmentResponse> current(Long vehicleId);
    Page<AssignmentResponse> vehicleHistory(Long vehicleId, Pageable pageable);
    Page<AssignmentResponse> driverHistory(Long driverId, Pageable pageable);
}