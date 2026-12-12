package com.example.server.access.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.Group;

import static com.example.server.entities.EntityEnums.Role;

/** {@code role} is the role the group gives its members on the document, or null if it has none. */
public record GroupResponse(
		UUID id,
		UUID documentId,
		String name,
		String description,
		UUID createdById,
		Instant createdAt,
		Role role) {

	public static GroupResponse from(Group group, Role role) {
		return new GroupResponse(
				group.getId(),
				group.getDocumentId(),
				group.getName(),
				group.getDescription(),
				group.getCreatedById(),
				group.getCreatedAt(),
				role);
	}
}
