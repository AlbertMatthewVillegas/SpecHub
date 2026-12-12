package com.example.server.change_requests.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.EntityEnums.ChangeRequestStatus;

/** A change request in a document's list (FR-4.1, FR-4.6). */
public record ChangeRequestSummary(
		UUID id,
		UUID documentId,
		String title,
		ChangeRequestStatus status,
		UUID sourceBranchId,
		String sourceBranchName,
		UUID targetBranchId,
		String targetBranchName,
		UUID createdById,
		String createdByName,
		Instant createdAt,
		Instant updatedAt,
		Instant closedAt,
		int commentCount) {
}
