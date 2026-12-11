package com.example.server.documents.dto;

import java.util.List;
import java.util.UUID;

/**
 * Replaces the branch's content with {@code blocks} as a new commit.
 *
 * @param baseCommitId the branch head the blocks were edited from; the save is refused if the branch has moved on
 */
public record UpdateDocumentBlocksRequest(
		UUID branchId,
		UUID baseCommitId,
		String rationale,
		List<DocumentBlockInput> blocks) {
}
