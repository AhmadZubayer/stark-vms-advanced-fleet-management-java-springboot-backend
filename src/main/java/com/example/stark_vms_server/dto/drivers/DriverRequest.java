package com.example.stark_vms_server.dto.drivers;

import com.example.stark_vms_server.entity.drivers.LicenseType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record DriverRequest(
        @NotBlank @Size(max = 150) String fullName,
        @NotBlank @Size(max = 20) String phone,
        @Email @Size(max = 150) String email,
        @NotBlank @Size(max = 50) String licenseNumber,
        @NotNull LicenseType licenseType,
        @NotNull LocalDate licenseExpiryDate,
        @Size(max = 50) String nidNumber,
        @Past LocalDate dateOfBirth,
        String address
) {}