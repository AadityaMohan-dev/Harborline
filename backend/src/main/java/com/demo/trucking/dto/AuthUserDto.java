package com.demo.trucking.dto;

import com.demo.trucking.model.Role;

public record AuthUserDto(String id, String email, Role role, String transporterId, String customerName) {
}
