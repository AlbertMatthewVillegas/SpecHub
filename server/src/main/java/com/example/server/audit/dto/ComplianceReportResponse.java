package com.example.server.audit.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.example.server.entities.EntityEnums.ApprovalDecision;
import static com.example.server.entities.EntityEnums.CheckResultStatus;
import static com.example.server.entities.EntityEnums.Role;
import static com.example.server.entities.EntityEnums.RuleSeverity;

/**
 * The compliance evidence for one version of a document (FR-7.5).
 *
 * @param approval who made it the approved version, or null if it never was
 * @param reviews reviewers' decisions on the change request merged as this version
 * @param history the versions that led to this one, itself included, newest first
 * @param checks the latest compliance run up to the approval, or the latest one when not approved; null if none
 */
public record ComplianceReportResponse(
		UUID documentId,
		String documentTitle,
		Version version,
		Approval approval,
		List<Review> reviews,
		List<Version> history,
		Checks checks,
		Instant generatedAt) {

	public record Version(
			UUID commitId,
			String branchName,
			String authorName,
			Instant createdAt,
			String rationale,
			boolean isRestore) {
	}

	/** @param isCurrent whether it still is the document's approved version */
	public record Approval(UUID approverId, String approverName, Instant approvedAt, boolean isCurrent) {
	}

	/** @param isInvalidated whether a later change cleared the decision before the merge */
	public record Review(
			String changeRequestTitle,
			String reviewerName,
			Role role,
			ApprovalDecision decision,
			String comment,
			Instant decidedAt,
			boolean isInvalidated) {
	}

	public record Checks(UUID runId, Instant ranAt, boolean passedGating, List<Result> results) {
	}

	public record Result(
			String ruleName,
			int ruleVersion,
			RuleSeverity severity,
			CheckResultStatus status,
			String explanation) {
	}
}
