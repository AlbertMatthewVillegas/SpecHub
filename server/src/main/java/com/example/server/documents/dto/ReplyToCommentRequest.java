package com.example.server.documents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReplyToCommentRequest(
		@NotBlank(message = "Comment text is required")
		@Size(max = 4000, message = "A comment must be no more than 4000 characters") String body) {
}
