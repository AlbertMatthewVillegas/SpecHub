package com.example.server.versioncontrol.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Creates a branch of a document (FR-2.2).
 *
 * @param fromCommitId the commit the branch starts at; defaults to the head of the default branch
 */
public record CreateBranchRequest(
		@NotNull(message = "Document ID is required") UUID documentId,
		@NotBlank(message = "Branch name is required")
		@Size(max = 100, message = "Branch name must be no more than 100 characters") String name,
		UUID fromCommitId) {
}
