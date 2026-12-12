package com.example.server.change_requests.merge;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.example.server.versioncontrol.diff.VersionDiff;

/**
 * Merges two versions that share a base, block by block (FR-4.2, FR-4.4). Blocks unchanged on both sides since
 * the base split the documents into chunks. In each chunk, a side that kept the base takes the other side's
 * change; both sides making the same change take it once; both sides changing it differently is a conflict,
 * which is never resolved automatically.
 *
 * @param <T> a block; only its hash is compared
 */
public final class ThreeWayMerge<T> {
	/** A run of the merged document: settled blocks, or a conflict between the two sides' changes. */
	public sealed interface Chunk<T> permits Settled, Conflict {
	}

	/** Blocks that go into the merge as they are. */
	public record Settled<T>(List<T> blocks) implements Chunk<T> {
	}

	/**
	 * Both sides changed the same base blocks differently.
	 *
	 * @param index the conflict's order among the merge's conflicts, from 0
	 */
	public record Conflict<T>(int index, List<T> base, List<T> source, List<T> target) implements Chunk<T> {
	}

	private final Function<T, String> hash;

	public ThreeWayMerge(Function<T, String> hash) {
		this.hash = hash;
	}

	/** The merge, in document order; consecutive settled blocks are grouped. */
	public List<Chunk<T>> merge(List<T> base, List<T> source, List<T> target) {
		Map<Integer, Integer> baseToSource = pairs(base, source);
		Map<Integer, Integer> baseToTarget = pairs(base, target);

		List<Chunk<T>> chunks = new ArrayList<>();
		List<T> settled = new ArrayList<>();
		int conflicts = 0;
		int previousBase = -1;
		int previousSource = -1;
		int previousTarget = -1;
		for (int b = 0; b <= base.size(); b++) {
			boolean end = b == base.size();
			if (!end && !(baseToSource.containsKey(b) && baseToTarget.containsKey(b))) {
				continue;
			}
			int s = end ? source.size() : baseToSource.get(b);
			int t = end ? target.size() : baseToTarget.get(b);
			// A base block kept by both sides, but not in order with the previous one on some side, is not stable.
			if (!end && (s <= previousSource || t <= previousTarget)) {
				continue;
			}
			List<T> baseChunk = base.subList(previousBase + 1, b);
			List<T> sourceChunk = source.subList(previousSource + 1, s);
			List<T> targetChunk = target.subList(previousTarget + 1, t);
			if (sameHashes(sourceChunk, baseChunk)) {
				settled.addAll(targetChunk);
			} else if (sameHashes(targetChunk, baseChunk) || sameHashes(sourceChunk, targetChunk)) {
				settled.addAll(sourceChunk);
			} else {
				if (!settled.isEmpty()) {
					chunks.add(new Settled<>(List.copyOf(settled)));
					settled.clear();
				}
				chunks.add(new Conflict<>(conflicts++, List.copyOf(baseChunk), List.copyOf(sourceChunk), List.copyOf(targetChunk)));
			}
			if (!end) {
				settled.add(source.get(s));
			}
			previousBase = b;
			previousSource = s;
			previousTarget = t;
		}
		if (!settled.isEmpty()) {
			chunks.add(new Settled<>(List.copyOf(settled)));
		}
		return chunks;
	}

	private Map<Integer, Integer> pairs(List<T> from, List<T> to) {
		Map<Integer, Integer> result = new HashMap<>();
		for (int[] match : VersionDiff.match(hashes(from), hashes(to))) {
			result.put(match[0], match[1]);
		}
		return result;
	}

	private List<String> hashes(List<T> blocks) {
		return blocks.stream().map(hash).toList();
	}

	private boolean sameHashes(List<T> left, List<T> right) {
		return hashes(left).equals(hashes(right));
	}
}
