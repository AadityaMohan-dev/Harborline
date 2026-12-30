package com.demo.trucking.dto;

public record DashboardSummaryDto(
        int totalContainers,
        int readyForPickup,
        int awaitingRelease,
        int inTransit,
        double averageDwellHours
) {
}
