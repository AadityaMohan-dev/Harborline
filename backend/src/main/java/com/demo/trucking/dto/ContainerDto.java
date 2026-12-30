package com.demo.trucking.dto;

import com.demo.trucking.model.ContainerStatus;
import com.demo.trucking.model.EquipmentType;
import com.demo.trucking.model.Location;
import java.time.Instant;

public record ContainerDto(
        String id,
        String containerNumber,
        String shipmentReference,
        String customerName,
        ContainerStatus status,
        Location location,
        Instant lastUpdatedAt,
        String statusSource,
        double dwellHours,
        Instant etaAt,
        Instant etaUpdatedAt,
        String etaSource,
        EquipmentType equipmentType,
        String assignmentId
) {
}
