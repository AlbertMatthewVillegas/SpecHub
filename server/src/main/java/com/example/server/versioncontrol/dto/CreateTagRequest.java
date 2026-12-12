package com.example.server.versioncontrol.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Tags a version with a name, such as "v2.0 approved" (FR-2.3). */
public record CreateTagRequest(
		@NotNull(message = "Document ID is required") UUID documentId,
		@NotNull(message = "Commit ID is required") UUID commitId,
		@NotBlank(message = "Tag name is required")
		@Size(max = 100, message = "Tag name must be no more than 100 characters") String name) {
}
