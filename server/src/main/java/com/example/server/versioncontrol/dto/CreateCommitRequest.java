package com.example.server.versioncontrol.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param collaborationSessionId the co-editing session the content comes from (FR-1.2), or null when there is none */
public record CreateCommitRequest(
		@NotNull(message = "Branch ID is required") UUID branchId,
		@NotBlank(message = "Commit rationale is required")
		@Size(max = 500, message = "Commit rationale must be no more than 500 characters") String rationale,
		UUID collaborationSessionId) {

	public CreateCommitRequest(UUID branchId, String rationale) {
		this(branchId, rationale, null);
	}
}
