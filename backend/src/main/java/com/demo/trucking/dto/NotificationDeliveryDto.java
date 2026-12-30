package com.demo.trucking.dto;

import com.demo.trucking.model.Milestone;
import com.demo.trucking.model.NotificationDeliveryStatus;
import java.time.Instant;

public record NotificationDeliveryDto(
        String id,
        String containerNumber,
        Milestone milestone,
        NotificationDeliveryStatus status,
        int attempts,
        Instant createdAt,
        Instant nextAttemptAt,
        Instant sentAt,
        String lastError
) {
}
