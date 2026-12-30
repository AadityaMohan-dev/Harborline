package com.demo.trucking.dto;

import jakarta.validation.constraints.NotBlank;

public record AssignmentRequest(
        @NotBlank String containerId,
        @NotBlank String truckId,
        @NotBlank String driverId,
        String overrideReason
) {
}
