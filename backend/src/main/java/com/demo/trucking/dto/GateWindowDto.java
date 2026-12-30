package com.demo.trucking.dto;

import java.time.Instant;

public record GateWindowDto(
        String id,
        String locationCode,
        String gateCode,
        Instant startsAt,
        Instant endsAt,
        int capacity,
        long bookedCount,
        long remainingCapacity
) {
}
