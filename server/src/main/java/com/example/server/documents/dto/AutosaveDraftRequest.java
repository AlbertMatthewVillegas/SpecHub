package com.example.server.documents.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

/**
 * Unsaved editor work for a branch.
 *
 * @param baseCommitId the branch head the draft was edited from
 * @param state the serialized editor state
 */
public record AutosaveDraftRequest(
		UUID branchId,
		UUID baseCommitId,
		@NotBlank(message = "Draft content is required") String state) {
}
