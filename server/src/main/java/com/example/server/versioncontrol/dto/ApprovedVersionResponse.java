package com.example.server.versioncontrol.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * A document's approved, official version (FR-2.6). All commit fields are null when no version is approved yet.
 */
public record ApprovedVersionResponse(
		UUID documentId,
		UUID commitId,
		UUID branchId,
		String branchName,
		String rationale,
		UUID authorId,
		String authorName,
		Instant committedAt,
		UUID approvedById,
		String approvedByName,
		Instant approvedAt) {
}
