package com.example.server.documents.dto;

import java.util.UUID;

/**
 * A new comment thread anchored to text. {@code blockId} and the anchor offsets refer to a block of
 * {@code commitId}; {@code anchorText} is the commented text, used to find the anchor again after edits.
 */
public record CreateCommentRequest(
		UUID commitId,
		UUID blockId,
		Integer anchorStart,
		Integer anchorEnd,
		String anchorText,
		String body) {
}
