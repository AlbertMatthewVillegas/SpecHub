package com.example.server.change_requests.dto;

import java.util.List;
import java.util.UUID;

/**
 * Whether and how a change request can be merged (FR-4.2, FR-4.4).
 *
 * @param state MERGED or CLOSED once the request is closed; otherwise UP_TO_DATE (the target already has every
 *     change), CLEAN (merges without conflicts) or CONFLICTS
 * @param sourceHeadCommitId the change request's branch head this status was worked out for; for a closed request,
 *     the heads and base are those recorded when it closed
 * @param targetHeadCommitId the target branch head this status was worked out for
 * @param blockedReason why merging is not possible now, or null
 */
public record MergeStatusResponse(
		String state,
		UUID sourceHeadCommitId,
		UUID targetHeadCommitId,
		UUID baseCommitId,
		List<MergeConflictResponse> conflicts,
		int unresolvedCount,
		boolean canMerge,
		String blockedReason) {
}
