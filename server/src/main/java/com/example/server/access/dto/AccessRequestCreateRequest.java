package com.example.server.access.dto;

import jakarta.validation.constraints.NotNull;

import static com.example.server.entities.EntityEnums.Role;

public record AccessRequestCreateRequest(@NotNull(message = "Choose the role you need") Role role) {
}
