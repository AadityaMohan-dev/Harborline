package com.demo.trucking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateDriverRequest(
        @NotBlank @Size(max = 128) String name,
        @NotNull Boolean available,
        @NotNull Instant availableFrom
) {
}
