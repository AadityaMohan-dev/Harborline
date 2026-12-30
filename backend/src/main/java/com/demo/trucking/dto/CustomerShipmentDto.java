package com.demo.trucking.dto;

import com.demo.trucking.model.ContainerStatus;
import java.time.Instant;

public record CustomerShipmentDto(String containerNumber, String shipmentReference,
                                  ContainerStatus status, Instant etaAt,
                                  Instant etaUpdatedAt, String etaSource) {
}
