package com.example.server.change_requests.dto;

import java.util.UUID;

/**
 * Comments on a change request (FR-4.5). Set {@code blockId} and {@code commitId} to comment on one change:
 * the changed block in the version it appears in.
 */
public record CreateChangeRequestCommentRequest(String body, UUID blockId, UUID commitId, String anchorText) {
}
