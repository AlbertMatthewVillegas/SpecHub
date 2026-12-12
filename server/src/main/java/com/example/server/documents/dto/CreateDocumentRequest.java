package com.example.server.documents.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateDocumentRequest(
		@NotBlank(message = "Document title is required")
		@Size(max = 120, message = "Document title must be no more than 120 characters") String title,
		@Size(max = 1000, message = "Document description must be no more than 1000 characters") String description) {
}
