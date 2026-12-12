package com.example.server.audit.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * What the read-only audit screens of a document start from (FR-7.7).
 *
 * @param actors the users in the document's audit log, to filter it by
 * @param versions every version of the document, newest first, to report on
 */
public record AuditorViewResponse(
		UUID documentId,
		String documentTitle,
		long entryCount,
		List<Actor> actors,
		List<Version> versions) {

	public record Actor(UUID id, String name) {
	}

	public record Version(
			UUID commitId,
			String branchName,
			String rationale,
			String authorName,
			Instant createdAt,
			boolean isApproved) {
	}
}
