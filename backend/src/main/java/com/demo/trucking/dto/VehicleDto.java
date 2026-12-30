package com.demo.trucking.dto;

import com.demo.trucking.model.EquipmentType;
import java.time.Instant;

public record VehicleDto(
        String id,
        String transporterId,
        String vehicleRegistration,
        String currentLocation,
        double distanceKm,
        EquipmentType equipmentType,
        boolean available,
        Instant availableFrom
) {
}
