package com.example.server.change_requests.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateChangeRequestRequest(
		@NotNull(message = "Source branch is required") UUID sourceBranchId,
		@NotNull(message = "Target branch is required") UUID targetBranchId,
		@NotBlank(message = "Change request title is required")
		@Size(max = 160, message = "Change request title must be no more than 160 characters") String title,
		@Size(max = 1000, message = "Change request description must be no more than 1000 characters") String description) {
}
