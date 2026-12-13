package com.example.server.ai.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Possible problems found by the AI. They are advice: they are not check results and never affect merge gates. */
public record AiComplianceCheckResponse(
		UUID documentId, Instant checkedAt, int blockCount, List<Finding> findings) {

	/**
	 * @param blockIndex position of the block in the request, or null when the problem is not in one place
	 * @param locationStart start of the quoted text in the block, or null when it is about the whole block
	 * @param suggestion how to fix it; may be empty
	 */
	public record Finding(
			String explanation, String suggestion, Integer blockIndex, Integer locationStart, Integer locationEnd) {
	}
}
