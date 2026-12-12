package com.example.server.versioncontrol.dto;

import java.util.List;
import java.util.UUID;

/**
 * Whether the document has at most one approved version and the commits agree with it (FR-2.6).
 *
 * @param flaggedCommitIds commits marked approved
 */
public record ApprovedVersionCheckResponse(
		UUID documentId,
		UUID approvedCommitId,
		List<UUID> flaggedCommitIds,
		boolean consistent) {
}
