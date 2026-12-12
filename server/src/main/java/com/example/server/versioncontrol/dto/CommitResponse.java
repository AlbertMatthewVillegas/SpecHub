package com.example.server.versioncontrol.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.Commit;

public record CommitResponse(
		UUID id,
		UUID documentId,
		UUID branchId,
		UUID authorId,
		String rationale,
		String contentHash,
		boolean isRestore,
		UUID restoredFromCommitId,
		Instant createdAt) {

	public static CommitResponse from(Commit commit) {
		return new CommitResponse(
				commit.getId(),
				commit.getDocumentId(),
				commit.getBranchId(),
				commit.getAuthorId(),
				commit.getRationale(),
				commit.getContentHash(),
				commit.isRestore(),
				commit.getRestoredFromCommitId(),
				commit.getCreatedAt());
	}
}
