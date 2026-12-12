package com.example.server.merge_gates.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.server.entities.EntityEnums.ApprovalDecision;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.Role;

/**
 * Whether a change request meets its target branch's gates (FR-6.2, FR-6.3). While it is open the gates decide
 * merging; once merged they decide whether the merged version can be made the approved version.
 *
 * @param sourceHeadCommitId the version under review; send it back when deciding
 * @param blockers what is still missing, in words; empty when the gates are met or the target is not protected
 * @param cannotDecideReason why the current user cannot approve or request changes, or null
 * @param canApprove whether an approval by the current user would add something
 * @param canInvalidate whether the current user may clear the recorded decisions
 * @param canRunChecks whether the current user may run the compliance checks again
 */
public record MergeGateStatusResponse(
		UUID changeRequestId,
		UUID documentId,
		ChangeRequestStatus status,
		boolean isProtected,
		boolean satisfied,
		List<String> blockers,
		UUID sourceHeadCommitId,
		Checks checks,
		Approvals approvals,
		String cannotDecideReason,
		boolean canApprove,
		boolean canInvalidate,
		boolean canRunChecks,
		MergedVersion mergedVersion) {

	public enum CheckState {
		PASSED, FAILED, OUTDATED, NOT_RUN
	}

	/** The gating compliance checks; OUTDATED when the rules changed after they ran. */
	public record Checks(boolean required, CheckState state, UUID runId, Instant completedAt, List<Failure> failures) {
	}

	public record Failure(String ruleName, String explanation) {
	}

	public record Approvals(
			int requiredCount,
			int approvedCount,
			List<Role> requiredRoles,
			List<Role> missingRoles,
			List<Decision> decisions) {
	}

	/** A reviewer's latest decision. {@code isCurrent} is false once new commits or a user invalidated it. */
	public record Decision(
			UUID id,
			UUID approverId,
			String approverName,
			Role approverRole,
			ApprovalDecision decision,
			String comment,
			Instant createdAt,
			boolean isCurrent) {
	}

	/** The result of a merge into the default branch; null otherwise. */
	public record MergedVersion(UUID commitId, boolean isApproved, UUID approvedCommitId, boolean canSetApproved) {
	}
}
