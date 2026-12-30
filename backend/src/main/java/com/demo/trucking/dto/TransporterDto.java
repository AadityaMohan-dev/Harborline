package com.demo.trucking.dto;

import java.time.Instant;

public record TransporterDto(String id, String name, Instant createdAt) {
}
