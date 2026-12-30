package com.demo.trucking.service;

import com.demo.trucking.dto.ContainerEventDto;
import com.demo.trucking.dto.MockStatusEventRequest;
import com.demo.trucking.dto.MockStatusEventResponse;
import com.demo.trucking.exception.ApiException;
import com.demo.trucking.model.Container;
import com.demo.trucking.model.ContainerStatusEvent;
import com.demo.trucking.model.Location;
import com.demo.trucking.repository.ContainerRepository;
import com.demo.trucking.repository.ContainerStatusEventRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MockIntegrationService {
    private final ContainerRepository containers;
    private final ContainerStatusEventRepository events;

    public MockIntegrationService(ContainerRepository containers, ContainerStatusEventRepository events) {
        this.containers = containers;
        this.events = events;
    }

    @Transactional
    public MockStatusEventResponse ingestStatusEvent(MockStatusEventRequest request) {
        Container container = containers.findByContainerNumberForUpdate(request.containerNumber())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Container not found"));
        String source = request.sourceSystem().name();

        ContainerStatusEvent existing = events.findBySourceAndSourceEventId(source, request.sourceEventId())
                .orElse(null);
        if (existing != null) {
            if (!existing.containerId().equals(container.getId())) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Source event ID has already been used for another container");
            }
            return response(existing, request.sourceEventId(), true, false);
        }

        Instant receivedAt = Instant.now();
        Location location = new Location(request.locationCode(), request.locationName(), request.locationType());
        ContainerStatusEvent event = new ContainerStatusEvent(
                UUID.randomUUID().toString(), container, request.status(), location, request.occurredAt(),
                receivedAt, source, request.sourceEventId());
        try {
            events.saveAndFlush(event);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "Source event ID has already been accepted");
        }

        boolean currentStateUpdated = request.occurredAt().isAfter(container.getLastUpdatedAt());
        if (currentStateUpdated) {
            container.updateExternalStatus(request.status(), location, request.occurredAt(), source);
        }
        return response(event, request.sourceEventId(), false, currentStateUpdated);
    }

    private MockStatusEventResponse response(ContainerStatusEvent event, String sourceEventId,
                                             boolean duplicate, boolean currentStateUpdated) {
        ContainerEventDto eventDto = new ContainerEventDto(event.id(), event.containerId(), event.status(),
                event.location(), event.occurredAt(), event.receivedAt(), event.source(), event.milestone(),
                event.note());
        return new MockStatusEventResponse(eventDto, sourceEventId, duplicate, currentStateUpdated);
    }
}
