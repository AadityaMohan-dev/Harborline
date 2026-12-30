package com.demo.trucking.dto;

import java.time.Instant;

public record DriverDto(
        String id,
        String transporterId,
        String name,
        boolean available,
        Instant availableFrom
) {
}
