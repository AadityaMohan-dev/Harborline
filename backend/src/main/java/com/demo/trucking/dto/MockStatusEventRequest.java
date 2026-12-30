package com.demo.trucking.dto;

import com.demo.trucking.model.ContainerStatus;
import com.demo.trucking.model.IntegrationSource;
import com.demo.trucking.model.LocationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record MockStatusEventRequest(
        @NotNull IntegrationSource sourceSystem,
        @NotBlank @Size(max = 128) String sourceEventId,
        @NotBlank @Size(max = 32) String containerNumber,
        @NotNull ContainerStatus status,
        @NotBlank @Size(max = 32) String locationCode,
        @NotBlank @Size(max = 128) String locationName,
        @NotNull LocationType locationType,
        @NotNull Instant occurredAt
) {
}
