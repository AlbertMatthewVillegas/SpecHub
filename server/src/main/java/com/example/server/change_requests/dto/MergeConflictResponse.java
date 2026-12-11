package com.example.server.change_requests.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.server.entities.EntityEnums.ConflictResolutionChoice;

/**
 * Blocks both branches changed differently since they split (FR-4.3). "Mine" is the change request's branch
 * ({@code source}); "theirs" is the branch it merges into ({@code target}).
 *
 * @param resolvedBlocks what the merge will use, once resolved
 */
public record MergeConflictResponse(
		UUID id,
		int index,
		List<ConflictBlock> base,
		List<ConflictBlock> source,
		List<ConflictBlock> target,
		ConflictResolutionChoice resolution,
		List<ConflictBlock> resolvedBlocks,
		UUID resolvedById,
		String resolvedByName,
		Instant resolvedAt) {
}
