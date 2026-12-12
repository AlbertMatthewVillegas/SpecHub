package com.example.server.change_requests.dto;

import java.time.Instant;
import java.util.UUID;

/** A comment on a change request, or on one change in it when {@code blockId} is set (FR-4.5). */
public record ChangeRequestCommentResponse(
		UUID id,
		UUID changeRequestId,
		UUID blockId,
		UUID commitId,
		String anchorText,
		UUID authorId,
		String authorName,
		String body,
		Instant createdAt) {
}
