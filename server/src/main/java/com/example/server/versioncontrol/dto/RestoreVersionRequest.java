package com.example.server.versioncontrol.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Restores an earlier version as a new commit on a branch (FR-2.5).
 *
 * @param commitId the earlier version whose content becomes the branch's latest
 * @param baseCommitId the branch head the user saw; when given, the restore is refused if the branch has moved on
 */
public record RestoreVersionRequest(
		@NotNull(message = "Branch ID is required") UUID branchId,
		@NotNull(message = "Commit ID is required") UUID commitId,
		UUID baseCommitId,
		@Size(max = 500, message = "The change description must be no more than 500 characters") String rationale) {
}
