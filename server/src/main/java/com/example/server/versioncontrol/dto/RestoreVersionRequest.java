package com.example.server.versioncontrol.dto;

import java.util.UUID;

/**
 * Restores an earlier version as a new commit on a branch (FR-2.5).
 *
 * @param commitId the earlier version whose content becomes the branch's latest
 * @param baseCommitId the branch head the user saw; when given, the restore is refused if the branch has moved on
 */
public record RestoreVersionRequest(UUID branchId, UUID commitId, UUID baseCommitId, String rationale) {
}
