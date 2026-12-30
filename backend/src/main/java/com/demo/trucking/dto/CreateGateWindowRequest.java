package com.demo.trucking.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateGateWindowRequest(
        @NotBlank @Size(max = 32) String locationCode,
        @NotBlank @Size(max = 32) String gateCode,
        @NotNull Instant startsAt,
        @NotNull Instant endsAt,
        @Min(1) @Max(200) int capacity
) {
}
