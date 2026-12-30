package com.demo.trucking.dto;

import com.demo.trucking.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 12, max = 128) String password,
        @NotNull Role role,
        @Size(max = 64) String transporterId,
        @Size(max = 128) String customerName) {
}
