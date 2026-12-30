package com.demo.trucking.dto;

import com.demo.trucking.model.Milestone;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record RecordMilestoneRequest(
        @NotNull Milestone milestone,
        Instant etaAt,
        @Size(max = 1000) String note
) {
}
