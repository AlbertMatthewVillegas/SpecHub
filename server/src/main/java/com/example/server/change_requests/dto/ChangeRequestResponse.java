package com.example.server.change_requests.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.ChangeRequest;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;

public record ChangeRequestResponse(
		UUID id,
		UUID documentId,
		UUID sourceBranchId,
		UUID targetBranchId,
		String title,
		String description,
		ChangeRequestStatus status,
		UUID createdById,
		UUID mergedCommitId,
		UUID closedById,
		Instant closedAt,
		String closingComment,
		Instant createdAt,
		Instant updatedAt) {

	public static ChangeRequestResponse from(ChangeRequest changeRequest) {
		return new ChangeRequestResponse(
				changeRequest.getId(),
				changeRequest.getDocumentId(),
				changeRequest.getSourceBranchId(),
				changeRequest.getTargetBranchId(),
				changeRequest.getTitle(),
				changeRequest.getDescription(),
				changeRequest.getStatus(),
				changeRequest.getCreatedById(),
				changeRequest.getMergedCommitId(),
				changeRequest.getClosedById(),
				changeRequest.getClosedAt(),
				changeRequest.getClosingComment(),
				changeRequest.getCreatedAt(),
				changeRequest.getUpdatedAt());
	}
}
