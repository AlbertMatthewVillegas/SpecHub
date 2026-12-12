package com.example.server.versioncontrol.dto;

import java.util.UUID;

/** @param collaborationSessionId the co-editing session the content comes from (FR-1.2), or null when there is none */
public record CreateCommitRequest(UUID branchId, String rationale, UUID collaborationSessionId) {

	public CreateCommitRequest(UUID branchId, String rationale) {
		this(branchId, rationale, null);
	}
}
