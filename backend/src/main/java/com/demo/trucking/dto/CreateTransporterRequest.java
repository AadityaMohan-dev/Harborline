package com.demo.trucking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTransporterRequest(@NotBlank @Size(max = 128) String name) {
}
