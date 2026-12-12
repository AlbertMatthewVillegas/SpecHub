package com.example.server.merge_gates.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A reviewer's decision on a change request (FR-6.3).
 *
 * @param sourceHeadCommitId the version the reviewer looked at; refused if the branch has moved since
 * @param comment optional when approving, required when requesting changes
 */
public record ApprovalDecisionRequest(
		@NotNull(message = "Change request ID is required") UUID changeRequestId,
		UUID sourceHeadCommitId,
		@Size(max = 255, message = "The comment must be no more than 255 characters") String comment) {
}
