package com.example.server.documents.dto;

import java.util.List;
import java.util.UUID;

/**
 * Replaces the branch's content with {@code blocks} as a new commit.
 *
 * @param baseCommitId the branch head the blocks were edited from; the save is refused if the branch has moved on
 * @param collaborationSessionId the co-editing session the blocks come from (FR-1.2), or null when edited alone
 */
public record UpdateDocumentBlocksRequest(
		UUID branchId,
		UUID baseCommitId,
		String rationale,
		List<DocumentBlockInput> blocks,
		UUID collaborationSessionId) {

	public UpdateDocumentBlocksRequest(UUID branchId, UUID baseCommitId, String rationale, List<DocumentBlockInput> blocks) {
		this(branchId, baseCommitId, rationale, blocks, null);
	}
}
