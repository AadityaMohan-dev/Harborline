package com.demo.trucking.service;

import com.demo.trucking.dto.OperationsReportDto;
import com.demo.trucking.dto.OperationsReportDto.TransporterActivity;
import com.demo.trucking.dto.OperationsReportDto.UnavailableMetric;
import com.demo.trucking.model.Assignment;
import com.demo.trucking.model.Container;
import com.demo.trucking.model.ContainerStatus;
import com.demo.trucking.model.ContainerStatusEvent;
import com.demo.trucking.model.Milestone;
import com.demo.trucking.repository.AssignmentRepository;
import com.demo.trucking.repository.ContainerRepository;
import com.demo.trucking.repository.ContainerStatusEventRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportingService {
    private static final String CONFIRMED = "CONFIRMED";
    private static final String SYNTHETIC_HISTORY = "Synthetic demo history";
    private static final List<UnavailableMetric> UNAVAILABLE_METRICS = List.of(
            new UnavailableMetric("DETENTION_COST",
                    "Free-time rules, agreed rates, and assessed charge records are not stored."),
            new UnavailableMetric("GATE_WAIT_TIME",
                    "Actual truck arrival and gate-entry timestamps are not captured."),
            new UnavailableMetric("TRANSPORTER_ON_TIME_RATE",
                    "Committed delivery windows and actual service-level outcomes are not recorded."),
            new UnavailableMetric("ETA_ACCURACY",
                    "Historical ETA revisions are not retained alongside actual delivery times.")
    );
    private static final List<String> DATA_NOTES = List.of(
            "Dwell hours are stored reported values; seeded demo values are synthetic and are not derived from status timestamps.",
            "Transit duration uses recorded IN_TRANSIT-to-DELIVERED milestones and excludes synthetic demo history.",
            "Transporter figures are assignment and delivered-container counts, not reliability or on-time rates."
    );

    private final ContainerRepository containers;
    private final ContainerStatusEventRepository events;
    private final AssignmentRepository assignments;

    public ReportingService(ContainerRepository containers, ContainerStatusEventRepository events,
                            AssignmentRepository assignments) {
        this.containers = containers;
        this.events = events;
        this.assignments = assignments;
    }

    @Transactional(readOnly = true)
    public OperationsReportDto operations() {
        List<Container> allContainers = containers.findAll();
        EnumMap<ContainerStatus, Integer> statusCounts = new EnumMap<>(ContainerStatus.class);
        for (ContainerStatus status : ContainerStatus.values()) {
            statusCounts.put(status, 0);
        }
        double dwellTotal = 0;
        for (Container container : allContainers) {
            statusCounts.compute(container.getStatus(), (status, count) -> count + 1);
            dwellTotal += container.getDwellHours();
        }
        double averageReportedDwell = allContainers.isEmpty()
                ? 0
                : roundToOneDecimal(dwellTotal / allContainers.size());

        List<Double> tripDurations = recordedTransitDurations();
        Double averageTransitHours = tripDurations.isEmpty()
                ? null
                : roundToOneDecimal(tripDurations.stream().mapToDouble(Double::doubleValue).average().orElseThrow());

        List<TransporterActivity> transporterActivity = transporterActivity();
        return new OperationsReportDto(
                Instant.now(),
                allContainers.size(),
                statusCounts,
                new OperationsReportDto.DwellSummary(allContainers.size(), averageReportedDwell),
                new OperationsReportDto.TransitSummary(tripDurations.size(), averageTransitHours),
                transporterActivity,
                UNAVAILABLE_METRICS,
                DATA_NOTES);
    }

    private List<Double> recordedTransitDurations() {
        Map<String, List<ContainerStatusEvent>> byContainer = new HashMap<>();
        for (ContainerStatusEvent event : events.findAllForReporting()) {
            if (event.milestone() != null && !SYNTHETIC_HISTORY.equalsIgnoreCase(event.source())) {
                byContainer.computeIfAbsent(event.containerId(), ignored -> new ArrayList<>()).add(event);
            }
        }

        List<Double> durations = new ArrayList<>();
        for (List<ContainerStatusEvent> containerEvents : byContainer.values()) {
            Instant transitAt = null;
            for (ContainerStatusEvent event : containerEvents) {
                if (event.milestone() == Milestone.IN_TRANSIT && transitAt == null) {
                    transitAt = event.occurredAt();
                } else if (event.milestone() == Milestone.DELIVERED && transitAt != null
                        && !event.occurredAt().isBefore(transitAt)) {
                    durations.add(Duration.between(transitAt, event.occurredAt()).toMillis() / 3_600_000.0);
                    break;
                }
            }
        }
        return durations;
    }

    private List<TransporterActivity> transporterActivity() {
        Map<String, ActivityCounts> counts = new HashMap<>();
        for (Assignment assignment : assignments.findAllForReporting()) {
            if (!CONFIRMED.equals(assignment.status())) {
                continue;
            }
            ActivityCounts activity = counts.computeIfAbsent(assignment.truckTransporterId(),
                    ignored -> new ActivityCounts(assignment.truckTransporterId(),
                            assignment.truckTransporterName()));
            activity.confirmedAssignments++;
            if (assignment.containerStatus() == ContainerStatus.DELIVERED) {
                activity.deliveredAssignments++;
            }
        }
        return counts.values().stream()
                .map(ActivityCounts::toDto)
                .sorted(Comparator.comparing(TransporterActivity::transporterName,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private double roundToOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static final class ActivityCounts {
        private final String transporterId;
        private final String transporterName;
        private int confirmedAssignments;
        private int deliveredAssignments;

        private ActivityCounts(String transporterId, String transporterName) {
            this.transporterId = transporterId;
            this.transporterName = transporterName;
        }

        private TransporterActivity toDto() {
            return new TransporterActivity(transporterId, transporterName,
                    confirmedAssignments, deliveredAssignments);
        }
    }
}
