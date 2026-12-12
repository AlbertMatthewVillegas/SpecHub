package com.example.server.merge_gates.dto;

import java.util.UUID;

/**
 * A reviewer's decision on a change request (FR-6.3).
 *
 * @param sourceHeadCommitId the version the reviewer looked at; refused if the branch has moved since
 * @param comment optional when approving, required when requesting changes
 */
public record ApprovalDecisionRequest(UUID changeRequestId, UUID sourceHeadCommitId, String comment) {
}
