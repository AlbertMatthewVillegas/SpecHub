package com.example.server.versioncontrol.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.server.entities.EntityEnums.DocumentBlockType;
import com.example.server.versioncontrol.diff.VersionDiff;

/**
 * Two versions compared side by side at paragraph and clause level (FR-3.3), with each change classified
 * (FR-3.4) and attributed to the commit that made it (FR-3.5).
 *
 * @param fromIsAncestor whether {@code from} is in {@code to}'s history; otherwise some differences come from
 *     the {@code from} side and have no attribution
 * @param rows in document order; unchanged rows are left out when only changes were asked for
 */
public record VersionComparisonResponse(
		UUID documentId,
		VersionSummary from,
		VersionSummary to,
		Summary summary,
		boolean fromIsAncestor,
		List<Row> rows) {

	public record VersionSummary(
			UUID commitId,
			UUID branchId,
			String branchName,
			String rationale,
			UUID authorId,
			String authorName,
			Instant createdAt,
			boolean isApproved,
			List<TagSummary> tags) {
	}

	/** How many blocks of each kind; a move counts once. */
	public record Summary(int added, int deleted, int modified, int moved, int unchanged) {
	}

	public record Block(UUID blockId, DocumentBlockType type, String clauseNumber, Integer depth, String text, int position) {
	}

	/** The commit that made a change, with its author and rationale. */
	public record Attribution(UUID commitId, UUID authorId, String authorName, String rationale, Instant createdAt) {
	}

	public record Row(
			VersionDiff.RowType type,
			VersionDiff.MoveRole moveRole,
			Integer moveId,
			Block before,
			Block after,
			List<VersionDiff.Segment> segments,
			boolean formattingOnly,
			Attribution attribution) {
	}
}
