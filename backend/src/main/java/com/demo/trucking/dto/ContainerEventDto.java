package com.demo.trucking.dto;

import com.demo.trucking.model.ContainerStatus;
import com.demo.trucking.model.Location;
import com.demo.trucking.model.Milestone;
import java.time.Instant;

public record ContainerEventDto(
        String id,
        String containerId,
        ContainerStatus status,
        Location location,
        Instant occurredAt,
        Instant receivedAt,
        String source,
        Milestone milestone,
        String note
) {
}
