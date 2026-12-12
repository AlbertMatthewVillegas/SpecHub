package com.example.server.access.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.AccessRequest;
import com.example.server.entities.User;

import static com.example.server.entities.EntityEnums.AccessRequestStatus;
import static com.example.server.entities.EntityEnums.Role;

public record AccessRequestResponse(
		UUID id,
		UUID documentId,
		UUID requesterId,
		String requesterEmail,
		String requesterName,
		Role requestedRole,
		AccessRequestStatus status,
		Instant createdAt,
		Instant decidedAt) {

	public static AccessRequestResponse from(AccessRequest request, User requester) {
		String email = requester == null ? null : requester.getEmail();
		String name = requester == null ? null : requester.getDisplayName();
		return new AccessRequestResponse(
				request.getId(),
				request.getDocumentId(),
				request.getRequesterId(),
				email,
				name == null || name.isBlank() ? email : name,
				request.getRequestedRole(),
				request.getStatus(),
				request.getCreatedAt(),
				request.getDecidedAt());
	}
}
