package com.demo.trucking.repository;

public interface ContainerDashboardSummary {
    Long getTotalContainers();

    Long getReadyForPickup();

    Long getAwaitingRelease();

    Long getInTransit();

    Double getAverageDwellHours();
}
