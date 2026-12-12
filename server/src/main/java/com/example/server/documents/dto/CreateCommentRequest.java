package com.example.server.documents.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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
		@NotBlank(message = "Comment text is required")
		@Size(max = 4000, message = "A comment must be no more than 4000 characters") String body) {
}
