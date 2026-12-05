package com.example.stark_vms_server.service.drivers;

import com.example.stark_vms_server.dto.drivers.DriverRequest;
import com.example.stark_vms_server.dto.drivers.DriverResponse;
import com.example.stark_vms_server.entity.drivers.DriverFileType;
import com.example.stark_vms_server.entity.drivers.DriverStatus;
import java.net.URI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

public interface DriverService {
    DriverResponse create(DriverRequest request);
    DriverResponse update(Long id, DriverRequest request);
    DriverResponse getById(Long id);
    Page<DriverResponse> list(String q, DriverStatus status, Pageable pageable);
    DriverResponse changeStatus(Long id, DriverStatus status);
    DriverResponse uploadFile(Long id, DriverFileType type, MultipartFile file);
    URI downloadFile(Long id, DriverFileType type);
    void delete(Long id);
}