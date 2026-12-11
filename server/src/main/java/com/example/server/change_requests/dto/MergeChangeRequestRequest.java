package com.example.server.change_requests.dto;

import java.util.UUID;

/**
 * Merges a change request (FR-4.4). The heads are those the user reviewed; the merge is refused if either branch
 * has moved since, so nothing is merged that was not shown.
 *
 * @param rationale the merge commit's rationale; defaults to "Merge change request: {title}"
 */
public record MergeChangeRequestRequest(UUID sourceHeadCommitId, UUID targetHeadCommitId, String rationale) {
}
