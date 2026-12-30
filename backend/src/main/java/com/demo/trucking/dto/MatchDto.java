package com.demo.trucking.dto;

import com.demo.trucking.model.EquipmentType;
import java.time.Instant;
import java.util.List;

public record MatchDto(
        String truckId,
        String vehicleRegistration,
        String transporterName,
        String driverId,
        String driverName,
        String currentLocation,
        double distanceKm,
        EquipmentType equipmentType,
        Instant availableFrom,
        int score,
        List<String> reasons
) {
}
