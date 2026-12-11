package com.example.server.documents.dto;

import java.util.List;
import java.util.UUID;

/**
 * A branch's current content.
 *
 * @param isApprovedVersion whether the head commit is the document's approved version (FR-2.6, FR-2.7)
 */
public record DocumentContentResponse(
		DocumentResponse document,
		UUID branchId,
		String branchName,
		UUID headCommitId,
		UUID approvedCommitId,
		boolean isApprovedVersion,
		List<DocumentBlockResponse> blocks) {
}
