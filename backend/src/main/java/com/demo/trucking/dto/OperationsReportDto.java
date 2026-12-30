package com.demo.trucking.dto;

import com.demo.trucking.model.ContainerStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record OperationsReportDto(
        Instant generatedAt,
        int totalContainers,
        Map<ContainerStatus, Integer> containersByStatus,
        DwellSummary dwell,
        TransitSummary transit,
        List<TransporterActivity> transporterActivity,
        List<UnavailableMetric> unavailableMetrics,
        List<String> dataNotes
) {
    public record DwellSummary(int sampleSize, double averageReportedHours) {
    }

    public record TransitSummary(int completedTrips, Double averageHours) {
    }

    public record TransporterActivity(
            String transporterId,
            String transporterName,
            int confirmedAssignments,
            int deliveredAssignments
    ) {
    }

    public record UnavailableMetric(String metric, String reason) {
    }
}
