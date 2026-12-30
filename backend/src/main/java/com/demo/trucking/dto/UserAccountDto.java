package com.demo.trucking.dto;

import com.demo.trucking.model.Role;
import java.time.Instant;

public record UserAccountDto(String id, String email, Role role, String transporterId,
                             String customerName, boolean enabled, Instant createdAt) {
}
