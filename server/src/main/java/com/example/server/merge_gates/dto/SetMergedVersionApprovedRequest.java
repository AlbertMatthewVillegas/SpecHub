package com.example.server.merge_gates.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/**
 * Makes the version a change request was merged as the document's approved version (FR-6.6).
 *
 * @param expectedApprovedCommitId the approved version the user saw, or null
 */
public record SetMergedVersionApprovedRequest(
		@NotNull(message = "Change request ID is required") UUID changeRequestId,
		UUID expectedApprovedCommitId) {
}
