package com.example.server.access.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateGroupRequest(
		@NotBlank(message = "Group name is required")
		@Size(max = 100, message = "Group name must be no more than 100 characters") String name,
		@Size(max = 255, message = "Group description must be no more than 255 characters") String description) {
}
