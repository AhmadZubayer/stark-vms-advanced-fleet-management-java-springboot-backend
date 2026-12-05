package com.example.stark_vms_server.dto.vehicle;

import com.example.stark_vms_server.entity.vehicle.Vehicle;

public record VehicleResponse(
        Long id,
        String vehicleNumber,
        String brand,
        String company,
        String model,
        String type,
        String status,
        boolean hasPhoto
) {
    public static VehicleResponse from(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getVehicleNumber(),
                vehicle.getBrand(),
                vehicle.getCompany(),
                vehicle.getModel(),
                vehicle.getType(),
                vehicle.getStatus(),
                vehicle.getPhotoPath() != null
        );
    }
}
