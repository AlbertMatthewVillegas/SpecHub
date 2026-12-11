package com.example.server.access.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.Group;

public record GroupResponse(
		UUID id,
		UUID documentId,
		String name,
		String description,
		UUID createdById,
		Instant createdAt) {

	public static GroupResponse from(Group group) {
		return new GroupResponse(
				group.getId(),
				group.getDocumentId(),
				group.getName(),
				group.getDescription(),
				group.getCreatedById(),
				group.getCreatedAt());
	}
}
