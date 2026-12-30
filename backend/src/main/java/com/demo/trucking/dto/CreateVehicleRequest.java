package com.demo.trucking.dto;

import com.demo.trucking.model.EquipmentType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateVehicleRequest(
        @NotBlank @Size(max = 32) String vehicleRegistration,
        @NotBlank @Size(max = 32) String currentLocation,
        @NotNull @DecimalMin(value = "0.0", inclusive = true) Double distanceKm,
        @NotNull EquipmentType equipmentType,
        @NotNull Boolean available,
        @NotNull Instant availableFrom
) {
}
