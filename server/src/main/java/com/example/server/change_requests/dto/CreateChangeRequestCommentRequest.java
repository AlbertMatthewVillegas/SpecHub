package com.example.server.change_requests.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Comments on a change request (FR-4.5). Set {@code blockId} and {@code commitId} to comment on one change:
 * the changed block in the version it appears in.
 */
public record CreateChangeRequestCommentRequest(
		@NotBlank(message = "Comment text is required")
		@Size(max = 4000, message = "A comment must be no more than 4000 characters") String body,
		UUID blockId,
		UUID commitId,
		String anchorText) {
}
