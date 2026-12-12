package com.example.server.access.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RenameGroupRequest(
		@NotBlank(message = "Group name is required")
		@Size(max = 100, message = "Group name must be no more than 100 characters") String name) {
}
