package com.demo.trucking.dto;

import java.time.Instant;

public record AppointmentDto(
        String id,
        String assignmentId,
        String containerId,
        String containerNumber,
        String transporterId,
        String transporterName,
        String gateWindowId,
        String locationCode,
        String gateCode,
        Instant startsAt,
        Instant endsAt,
        String status,
        String bookedBy,
        Instant bookedAt
) {
}
