package com.demo.trucking.dto;

public record MockStatusEventResponse(
        ContainerEventDto event,
        String sourceEventId,
        boolean duplicate,
        boolean currentStateUpdated
) {
}
