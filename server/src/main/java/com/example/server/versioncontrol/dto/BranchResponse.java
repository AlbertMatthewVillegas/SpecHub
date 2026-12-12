package com.example.server.versioncontrol.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.Branch;

/** An active branch of a document (FR-2.2). */
public record BranchResponse(
		UUID id,
		UUID documentId,
		String name,
		UUID headCommitId,
		boolean isDefault,
		UUID createdById,
		Instant createdAt) {

	public static BranchResponse from(Branch branch, UUID defaultBranchId) {
		return new BranchResponse(
				branch.getId(),
				branch.getDocumentId(),
				branch.getName(),
				branch.getHeadCommitId(),
				branch.getId().equals(defaultBranchId),
				branch.getCreatedById(),
				branch.getCreatedAt());
	}
}
