package com.example.server.versioncontrol.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One commit in a branch's history, with who made it and why (FR-2.4, FR-3.5).
 *
 * @param branchId the branch the commit was made on, which can differ from the branch whose history this is
 * @param isApproved whether this commit is the document's approved version
 * @param isHead whether this commit is the head of the branch whose history this is
 */
public record CommitHistoryEntry(
		UUID id,
		UUID branchId,
		String branchName,
		List<UUID> parentCommitIds,
		UUID authorId,
		String authorName,
		String rationale,
		boolean isRestore,
		boolean isApproved,
		boolean isHead,
		UUID restoredFromCommitId,
		List<TagSummary> tags,
		Instant createdAt) {
}
