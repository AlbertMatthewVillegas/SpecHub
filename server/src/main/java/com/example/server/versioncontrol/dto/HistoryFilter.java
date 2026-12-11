package com.example.server.versioncontrol.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Narrows a branch's history (FR-3.6). Every field is optional; set fields must all match.
 *
 * @param since commits made at or after this time
 * @param until commits made at or before this time
 * @param madeOnBranchId commits made on this branch, as opposed to inherited from the branch it was created from
 * @param tag commits with a tag of this name, ignoring case
 * @param taggedOnly commits with at least one tag
 * @param query text the commit's rationale contains, ignoring case
 */
public record HistoryFilter(
		UUID authorId,
		Instant since,
		Instant until,
		UUID madeOnBranchId,
		String tag,
		boolean taggedOnly,
		String query) {

	public static final HistoryFilter NONE = new HistoryFilter(null, null, null, null, null, false, null);

	public boolean isEmpty() {
		return authorId == null && since == null && until == null && madeOnBranchId == null
				&& (tag == null || tag.isBlank()) && !taggedOnly && (query == null || query.isBlank());
	}
}
