package com.example.server.documents.dto;

import java.util.List;
import java.util.UUID;

import com.example.server.entities.EntityEnums.Permission;

/**
 * The content of one commit of a branch: its head, or an earlier version when one was asked for.
 *
 * @param headCommitId the branch's current head, which new versions must be based on
 * @param commitId the commit whose blocks these are; equals {@code headCommitId} unless an earlier version was asked for
 * @param isApprovedVersion whether {@code commitId} is the document's approved version (FR-2.6, FR-2.7)
 * @param warning the FR-2.7 warning to show with this version; null when it is the approved version
 * @param permissions the requesting user's permissions on the document
 */
public record DocumentContentResponse(
		DocumentResponse document,
		UUID branchId,
		String branchName,
		UUID headCommitId,
		UUID commitId,
		UUID approvedCommitId,
		boolean isApprovedVersion,
		String warning,
		List<Permission> permissions,
		List<DocumentBlockResponse> blocks) {
}
