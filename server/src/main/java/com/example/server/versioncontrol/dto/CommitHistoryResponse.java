package com.example.server.versioncontrol.dto;

import java.util.List;
import java.util.UUID;

/**
 * A branch's history, newest first, possibly filtered (FR-2.4, FR-3.5, FR-3.6).
 *
 * @param hasMore whether more matching commits exist beyond {@code commits}
 * @param matchingCount how many commits of the history match the filter
 * @param totalCount how many commits the branch's history has
 * @param facets the authors, branches and tags in the whole history, to filter by
 */
public record CommitHistoryResponse(
		UUID branchId,
		String branchName,
		List<CommitHistoryEntry> commits,
		boolean hasMore,
		int matchingCount,
		int totalCount,
		Facets facets) {

	/** A value to filter by, with how many commits of the history have it. */
	public record Facet(UUID id, String name, int count) {
	}

	public record Facets(List<Facet> authors, List<Facet> branches, List<Facet> tags) {
	}
}
