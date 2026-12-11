package com.example.server.documents.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * An autosaved draft. {@code state} is omitted in autosave acknowledgements.
 *
 * @param isStale the branch has moved past the commit the draft was edited from
 */
public record DraftResponse(
		UUID id,
		UUID documentId,
		UUID branchId,
		UUID baseCommitId,
		boolean isStale,
		String state,
		Instant savedAt) {
}
