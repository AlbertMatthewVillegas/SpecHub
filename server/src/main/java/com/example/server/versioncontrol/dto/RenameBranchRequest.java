package com.example.server.versioncontrol.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Renames a branch (FR-2.2). */
public record RenameBranchRequest(
		@NotNull(message = "Branch ID is required") UUID branchId,
		@NotBlank(message = "Branch name is required")
		@Size(max = 100, message = "Branch name must be no more than 100 characters") String name) {
}
