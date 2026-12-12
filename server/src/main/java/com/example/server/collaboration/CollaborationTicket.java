package com.example.server.collaboration;

import java.time.Instant;
import java.util.UUID;

/** Who may open a co-editing connection, to which branch, and the access token that allowed it. */
public record CollaborationTicket(
		UUID userId,
		String userName,
		UUID documentId,
		UUID branchId,
		long clientId,
		UUID baseCommitId,
		UUID sessionId,
		String tokenHash,
		Instant tokenExpiresAt,
		Instant ticketExpiresAt) {
}
