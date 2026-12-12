package com.example.server.documents.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Replaces the branch's content with {@code blocks} as a new commit.
 *
 * @param baseCommitId the branch head the blocks were edited from; the save is refused if the branch has moved on
 * @param collaborationSessionId the co-editing session the blocks come from (FR-1.2), or null when edited alone
 */
public record UpdateDocumentBlocksRequest(
		UUID branchId,
		UUID baseCommitId,
		@NotBlank(message = "Describe what changed in this version")
		@Size(max = 500, message = "The change description must be no more than 500 characters") String rationale,
		@NotNull(message = "Document blocks are required")
		@Size(max = 5000, message = "A document can have no more than 5000 blocks")
		List<@NotNull(message = "Document blocks cannot be empty") @Valid DocumentBlockInput> blocks,
		UUID collaborationSessionId) {

	public UpdateDocumentBlocksRequest(UUID branchId, UUID baseCommitId, String rationale, List<DocumentBlockInput> blocks) {
		this(branchId, baseCommitId, rationale, blocks, null);
	}
}
