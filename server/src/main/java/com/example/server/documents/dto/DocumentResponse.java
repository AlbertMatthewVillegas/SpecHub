package com.example.server.documents.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.Document;

public record DocumentResponse(
		UUID id,
		String title,
		String description,
		UUID ownerId,
		UUID defaultBranchId,
		Instant createdAt,
		Instant updatedAt) {

	public static DocumentResponse from(Document document) {
		return new DocumentResponse(
				document.getId(),
				document.getTitle(),
				document.getDescription() == null ? "" : document.getDescription(),
				document.getOwnerId(),
				document.getDefaultBranchId(),
				document.getCreatedAt(),
				document.getUpdatedAt());
	}
}
