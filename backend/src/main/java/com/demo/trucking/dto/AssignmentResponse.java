package com.demo.trucking.dto;

import java.time.Instant;

public record AssignmentResponse(
        String id,
        String containerId,
        String truckId,
        String driverId,
        String status,
        Instant createdAt
) {
}
