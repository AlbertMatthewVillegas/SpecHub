package com.example.server.collaboration.dto;

import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Asks to co-edit a branch.
 *
 * @param clientId     the editor's Yjs client id, an unsigned 32-bit number that identifies its edits and cursor
 * @param baseCommitId the saved version the editor's content is based on
 * @param sessionId    the session the editor was in before it lost its connection; null when joining afresh
 */
public record JoinSessionRequest(
		@NotNull(message = "Document ID is required") UUID documentId,
		@NotNull(message = "Branch ID is required") UUID branchId,
		@NotNull(message = "A valid client ID is required")
		@Positive(message = "A valid client ID is required")
		@Max(value = 0xFFFF_FFFFL, message = "A valid client ID is required") Long clientId,
		UUID baseCommitId,
		UUID sessionId) {
}
