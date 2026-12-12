package com.example.server.change_requests.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.Permission;

/**
 * Everything the change request page shows (FR-4.1 to FR-4.6).
 *
 * @param compliance the latest compliance run on the request, or null
 * @param permissions the current user's permissions on the document
 * @param isAuthor whether the current user opened the request
 */
public record ChangeRequestDetailResponse(
		UUID id,
		UUID documentId,
		String documentTitle,
		UUID defaultBranchId,
		String title,
		String description,
		ChangeRequestStatus status,
		UUID sourceBranchId,
		String sourceBranchName,
		boolean sourceBranchDeleted,
		UUID targetBranchId,
		String targetBranchName,
		UUID createdById,
		String createdByName,
		Instant createdAt,
		Instant updatedAt,
		UUID mergedCommitId,
		UUID closedById,
		String closedByName,
		Instant closedAt,
		String closingComment,
		MergeStatusResponse merge,
		ComplianceSummary compliance,
		List<ChangeRequestCommentResponse> comments,
		List<Permission> permissions,
		boolean isAuthor) {

	/** The latest compliance run on the request (FR-5.4). */
	public record ComplianceSummary(UUID runId, UUID commitId, boolean passedGating, Instant completedAt) {
	}
}
