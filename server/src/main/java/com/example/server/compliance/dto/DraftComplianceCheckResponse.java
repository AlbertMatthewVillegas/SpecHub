package com.example.server.compliance.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.example.server.entities.EntityEnums.CheckResultStatus;
import static com.example.server.entities.EntityEnums.RuleSeverity;

public record DraftComplianceCheckResponse(
		UUID documentId,
		boolean passedGating,
		Instant checkedAt,
		int blockCount,
		List<Result> results) {

	/**
	 * One rule outcome. {@code blockIndex} is the position of the block in the request,
	 * or null when the draft has no blocks. Locations are character offsets in that block's text.
	 */
	public record Result(
			UUID ruleId,
			UUID ruleVersionId,
			String ruleName,
			int ruleVersionNumber,
			CheckResultStatus status,
			RuleSeverity severity,
			Integer blockIndex,
			Integer locationStart,
			Integer locationEnd,
			String explanation) {
	}
}
