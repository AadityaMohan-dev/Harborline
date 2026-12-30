package com.demo.trucking.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateNotificationPreferenceRequest(@NotNull Boolean emailEnabled) {
}
