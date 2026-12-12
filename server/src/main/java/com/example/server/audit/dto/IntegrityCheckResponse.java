package com.example.server.audit.dto;

import java.time.Instant;
import java.util.List;

/** The result of checking the whole audit trail (FR-7.4). */
public record IntegrityCheckResponse(
		boolean isValid,
		long entryCount,
		long fromSequence,
		long toSequence,
		List<BrokenLink> brokenLinks,
		Instant ranAt) {

	public record BrokenLink(long sequence, String description) {
	}
}
