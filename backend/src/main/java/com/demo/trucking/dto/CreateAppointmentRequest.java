package com.demo.trucking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAppointmentRequest(
        @NotBlank @Size(max = 64) String assignmentId,
        @NotBlank @Size(max = 64) String gateWindowId
) {
}
