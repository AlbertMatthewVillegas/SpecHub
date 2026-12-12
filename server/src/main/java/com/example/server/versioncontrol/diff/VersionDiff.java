package com.example.server.versioncontrol.diff;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.server.entities.EntityEnums.DocumentBlockType;

/**
 * Compares two versions block by block, that is at paragraph and clause level (FR-3.3), and classifies each
 * difference as added, deleted, modified or moved (FR-3.4).
 *
 * <ol>
 * <li>Blocks with the same content hash, in the same order, are unchanged: the longest common subsequence, after
 * trimming the common start and end. Very large differences use unique blocks only (patience diff).</li>
 * <li>Unmatched blocks with the same content on both sides moved.</li>
 * <li>Between two unchanged blocks, remaining blocks are paired in order when their words are similar enough:
 * those were modified, and carry a word-level diff.</li>
 * <li>What is left was deleted or added.</li>
 * </ol>
 */
public final class VersionDiff {
	/** One block of a version. {@code hash} covers its type, clause number and full content, formatting included. */
	public record Item(
			UUID id,
			DocumentBlockType type,
			String clauseNumber,
			Integer depth,
			String text,
			String hash,
			int position) {
	}

	public enum RowType { UNCHANGED, ADDED, DELETED, MODIFIED, MOVED }

	/** For moved content: the row where it was ({@code FROM}) or where it is now ({@code TO}). */
	public enum MoveRole { FROM, TO }

	public enum SegmentType { EQUAL, INSERT, DELETE }

	public record Segment(SegmentType type, String text) {
	}

	/**
	 * One row of the side-by-side comparison, in document order.
	 *
	 * @param moveId links the two rows of one move
	 * @param segments the word-level change, for modified blocks whose text changed
	 * @param formattingOnly the block's text is the same; only its formatting or numbering changed
	 */
	public record Row(
			RowType type,
			MoveRole moveRole,
			Integer moveId,
			Item before,
			Item after,
			List<Segment> segments,
			boolean formattingOnly) {
	}

	static final double MIN_SIMILARITY = 0.4;
	private static final long MAX_LCS_CELLS = 4_000_000L;
	private static final long MAX_PAIRING_COMPARISONS = 20_000L;
	private static final long MAX_WORD_DIFF_CELLS = 1_000_000L;
	private static final Pattern TOKEN = Pattern.compile("\\s+|[\\p{L}\\p{N}_]+|[^\\s\\p{L}\\p{N}_]");

	private VersionDiff() {
	}

	public static List<Row> diff(List<Item> from, List<Item> to) {
		int[][] anchors = anchors(from, to);
		boolean[] fromMatched = new boolean[from.size()];
		boolean[] toMatched = new boolean[to.size()];
		for (int[] anchor : anchors) {
			fromMatched[anchor[0]] = true;
			toMatched[anchor[1]] = true;
		}

		// Moves: unmatched content that appears unchanged on the other side.
		Map<Integer, Integer> moveFromTo = new HashMap<>();
		Map<Integer, Integer> moveToFrom = new HashMap<>();
		Map<String, Deque<Integer>> unmatchedByHash = new HashMap<>();
		for (int i = 0; i < from.size(); i++) {
			if (!fromMatched[i] && !isBlank(from.get(i))) {
				unmatchedByHash.computeIfAbsent(from.get(i).hash(), ignored -> new ArrayDeque<>()).add(i);
			}
		}
		for (int j = 0; j < to.size(); j++) {
			if (toMatched[j] || isBlank(to.get(j))) {
				continue;
			}
			Deque<Integer> candidates = unmatchedByHash.get(to.get(j).hash());
			if (candidates != null && !candidates.isEmpty()) {
				int i = candidates.poll();
				moveFromTo.put(i, j);
				moveToFrom.put(j, i);
			}
		}
		Map<Integer, Integer> moveIds = new HashMap<>();
		int nextMoveId = 1;
		for (int i = 0; i < from.size(); i++) {
			if (moveFromTo.containsKey(i)) {
				moveIds.put(i, nextMoveId++);
			}
		}

		List<Row> rows = new ArrayList<>();
		int previousFrom = -1;
		int previousTo = -1;
		for (int k = 0; k <= anchors.length; k++) {
			int nextFrom = k < anchors.length ? anchors[k][0] : from.size();
			int nextTo = k < anchors.length ? anchors[k][1] : to.size();
			List<Integer> gapFrom = range(previousFrom + 1, nextFrom);
			List<Integer> gapTo = range(previousTo + 1, nextTo);
			emitGap(from, to, gapFrom, gapTo, moveFromTo, moveToFrom, moveIds, rows);
			if (k < anchors.length) {
				rows.add(new Row(RowType.UNCHANGED, null, null, from.get(nextFrom), to.get(nextTo), null, false));
			}
			previousFrom = nextFrom;
			previousTo = nextTo;
		}
		return rows;
	}

	private static void emitGap(
			List<Item> from,
			List<Item> to,
			List<Integer> gapFrom,
			List<Integer> gapTo,
			Map<Integer, Integer> moveFromTo,
			Map<Integer, Integer> moveToFrom,
			Map<Integer, Integer> moveIds,
			List<Row> rows) {
		List<Integer> pairFrom = gapFrom.stream().filter(i -> !moveFromTo.containsKey(i)).toList();
		List<Integer> pairTo = gapTo.stream().filter(j -> !moveToFrom.containsKey(j)).toList();
		Map<Integer, Integer> pairs = pairModified(from, to, pairFrom, pairTo);

		int i = 0;
		int j = 0;
		while (i < gapFrom.size() || j < gapTo.size()) {
			if (i < gapFrom.size()) {
				int a = gapFrom.get(i);
				if (moveFromTo.containsKey(a)) {
					rows.add(new Row(RowType.MOVED, MoveRole.FROM, moveIds.get(a), from.get(a), to.get(moveFromTo.get(a)), null, false));
					i++;
					continue;
				}
				Integer paired = pairs.get(a);
				if (paired == null) {
					rows.add(new Row(RowType.DELETED, null, null, from.get(a), null, null, false));
					i++;
					continue;
				}
				if (j < gapTo.size() && gapTo.get(j).equals(paired)) {
					rows.add(modified(from.get(a), to.get(paired)));
					i++;
					j++;
					continue;
				}
			}
			int b = gapTo.get(j);
			Integer movedFrom = moveToFrom.get(b);
			if (movedFrom != null) {
				rows.add(new Row(RowType.MOVED, MoveRole.TO, moveIds.get(movedFrom), from.get(movedFrom), to.get(b), null, false));
			} else {
				rows.add(new Row(RowType.ADDED, null, null, null, to.get(b), null, false));
			}
			j++;
		}
	}

	/** Pairs similar blocks, keeping both sides in order; returns from index to to index. */
	private static Map<Integer, Integer> pairModified(List<Item> from, List<Item> to, List<Integer> gapFrom, List<Integer> gapTo) {
		Map<Integer, Integer> pairs = new HashMap<>();
		if (gapFrom.isEmpty() || gapTo.isEmpty()) {
			return pairs;
		}
		boolean exhaustive = (long) gapFrom.size() * gapTo.size() <= MAX_PAIRING_COMPARISONS;
		int start = 0;
		for (int a : gapFrom) {
			int best = -1;
			double bestScore = MIN_SIMILARITY - 1e-9;
			int end = exhaustive ? gapTo.size() : Math.min(gapTo.size(), start + 1);
			for (int index = start; index < end; index++) {
				int b = gapTo.get(index);
				double score = similarity(from.get(a), to.get(b));
				if (score > bestScore) {
					bestScore = score;
					best = index;
				}
			}
			if (best >= 0) {
				pairs.put(a, gapTo.get(best));
				start = best + 1;
				if (start >= gapTo.size()) {
					break;
				}
			}
		}
		return pairs;
	}

	private static Row modified(Item before, Item after) {
		boolean sameText = Objects.equals(text(before), text(after));
		return new Row(RowType.MODIFIED, null, null, before, after,
				sameText ? null : wordDiff(text(before), text(after)), sameText);
	}

	/** How alike two blocks' words are, from 0 to 1: the share of words they have in common. */
	static double similarity(Item left, Item right) {
		String leftText = text(left);
		String rightText = text(right);
		if (leftText.equals(rightText)) {
			return left.type() == right.type() ? 1.0 : 0.9;
		}
		List<String> leftWords = words(leftText);
		List<String> rightWords = words(rightText);
		if (leftWords.isEmpty() || rightWords.isEmpty()) {
			return 0;
		}
		Map<String, Integer> counts = new HashMap<>();
		leftWords.forEach(word -> counts.merge(word, 1, Integer::sum));
		int common = 0;
		for (String word : rightWords) {
			Integer count = counts.get(word);
			if (count != null && count > 0) {
				common++;
				counts.put(word, count - 1);
			}
		}
		double score = 2.0 * common / (leftWords.size() + rightWords.size());
		return left.type() == right.type() ? score : score * 0.9;
	}

	/** The word-level change from one text to another, as runs of equal, inserted and deleted text. */
	public static List<Segment> wordDiff(String before, String after) {
		List<String> left = tokens(before);
		List<String> right = tokens(after);
		int prefix = 0;
		while (prefix < left.size() && prefix < right.size() && left.get(prefix).equals(right.get(prefix))) {
			prefix++;
		}
		int suffix = 0;
		while (suffix < left.size() - prefix && suffix < right.size() - prefix
				&& left.get(left.size() - 1 - suffix).equals(right.get(right.size() - 1 - suffix))) {
			suffix++;
		}
		List<Segment> segments = new ArrayList<>();
		add(segments, SegmentType.EQUAL, String.join("", left.subList(0, prefix)));
		List<String> leftMiddle = left.subList(prefix, left.size() - suffix);
		List<String> rightMiddle = right.subList(prefix, right.size() - suffix);
		if ((long) leftMiddle.size() * rightMiddle.size() > MAX_WORD_DIFF_CELLS) {
			add(segments, SegmentType.DELETE, String.join("", leftMiddle));
			add(segments, SegmentType.INSERT, String.join("", rightMiddle));
		} else {
			int[][] matches = lcs(leftMiddle, rightMiddle);
			int i = 0;
			int j = 0;
			for (int[] match : matches) {
				add(segments, SegmentType.DELETE, String.join("", leftMiddle.subList(i, match[0])));
				add(segments, SegmentType.INSERT, String.join("", rightMiddle.subList(j, match[1])));
				add(segments, SegmentType.EQUAL, leftMiddle.get(match[0]));
				i = match[0] + 1;
				j = match[1] + 1;
			}
			add(segments, SegmentType.DELETE, String.join("", leftMiddle.subList(i, leftMiddle.size())));
			add(segments, SegmentType.INSERT, String.join("", rightMiddle.subList(j, rightMiddle.size())));
		}
		add(segments, SegmentType.EQUAL, String.join("", left.subList(left.size() - suffix, left.size())));
		return segments;
	}

	/** Appends text, merging it into the previous segment of the same type. */
	private static void add(List<Segment> segments, SegmentType type, String text) {
		if (text.isEmpty()) {
			return;
		}
		if (!segments.isEmpty() && segments.get(segments.size() - 1).type() == type) {
			Segment last = segments.remove(segments.size() - 1);
			segments.add(new Segment(type, last.text() + text));
		} else {
			segments.add(new Segment(type, text));
		}
	}

	/** Pairs of matching indexes (unchanged blocks), increasing on both sides. */
	private static int[][] anchors(List<Item> from, List<Item> to) {
		return match(from.stream().map(Item::hash).toList(), to.stream().map(Item::hash).toList());
	}

	/**
	 * Matches equal values of two sequences in order, as index pairs increasing on both sides: the longest common
	 * subsequence after trimming the common start and end, or for very large differences only values that occur
	 * once on each side. Used for block hashes by the comparison and by three-way merging.
	 */
	public static int[][] match(List<String> from, List<String> to) {
		List<int[]> result = new ArrayList<>();
		int prefix = 0;
		while (prefix < from.size() && prefix < to.size() && from.get(prefix).equals(to.get(prefix))) {
			result.add(new int[] {prefix, prefix});
			prefix++;
		}
		int suffix = 0;
		while (suffix < from.size() - prefix && suffix < to.size() - prefix
				&& from.get(from.size() - 1 - suffix).equals(to.get(to.size() - 1 - suffix))) {
			suffix++;
		}
		List<String> fromMiddle = from.subList(prefix, from.size() - suffix);
		List<String> toMiddle = to.subList(prefix, to.size() - suffix);
		int[][] middle = (long) fromMiddle.size() * toMiddle.size() <= MAX_LCS_CELLS
				? lcs(fromMiddle, toMiddle)
				: patience(fromMiddle, toMiddle);
		for (int[] match : middle) {
			result.add(new int[] {match[0] + prefix, match[1] + prefix});
		}
		for (int k = suffix; k > 0; k--) {
			result.add(new int[] {from.size() - k, to.size() - k});
		}
		return result.toArray(new int[0][]);
	}

	/** Longest common subsequence by dynamic programming; returns matching index pairs in order. */
	private static int[][] lcs(List<String> left, List<String> right) {
		int n = left.size();
		int m = right.size();
		if (n == 0 || m == 0) {
			return new int[0][];
		}
		int[] table = new int[(n + 1) * (m + 1)];
		for (int i = n - 1; i >= 0; i--) {
			for (int j = m - 1; j >= 0; j--) {
				table[i * (m + 1) + j] = left.get(i).equals(right.get(j))
						? table[(i + 1) * (m + 1) + j + 1] + 1
						: Math.max(table[(i + 1) * (m + 1) + j], table[i * (m + 1) + j + 1]);
			}
		}
		List<int[]> matches = new ArrayList<>();
		int i = 0;
		int j = 0;
		while (i < n && j < m) {
			if (left.get(i).equals(right.get(j))) {
				matches.add(new int[] {i, j});
				i++;
				j++;
			} else if (table[(i + 1) * (m + 1) + j] >= table[i * (m + 1) + j + 1]) {
				i++;
			} else {
				j++;
			}
		}
		return matches.toArray(new int[0][]);
	}

	/** Matches values that occur exactly once on each side, keeping the longest run in order. */
	private static int[][] patience(List<String> left, List<String> right) {
		Map<String, Integer> leftCounts = new HashMap<>();
		Map<String, Integer> rightCounts = new HashMap<>();
		Map<String, Integer> rightIndex = new HashMap<>();
		left.forEach(value -> leftCounts.merge(value, 1, Integer::sum));
		for (int j = 0; j < right.size(); j++) {
			rightCounts.merge(right.get(j), 1, Integer::sum);
			rightIndex.put(right.get(j), j);
		}
		List<int[]> candidates = new ArrayList<>();
		for (int i = 0; i < left.size(); i++) {
			String value = left.get(i);
			if (leftCounts.get(value) == 1 && rightCounts.getOrDefault(value, 0) == 1) {
				candidates.add(new int[] {i, rightIndex.get(value)});
			}
		}
		// Longest increasing subsequence of the right-hand indexes.
		int[] tails = new int[candidates.size()];
		int[] previous = new int[candidates.size()];
		int length = 0;
		for (int k = 0; k < candidates.size(); k++) {
			int value = candidates.get(k)[1];
			int low = 0;
			int high = length;
			while (low < high) {
				int mid = (low + high) >>> 1;
				if (candidates.get(tails[mid])[1] < value) {
					low = mid + 1;
				} else {
					high = mid;
				}
			}
			previous[k] = low > 0 ? tails[low - 1] : -1;
			tails[low] = k;
			if (low == length) {
				length++;
			}
		}
		int[][] result = new int[length][];
		for (int k = length - 1, index = length > 0 ? tails[length - 1] : -1; k >= 0; k--, index = previous[index]) {
			result[k] = candidates.get(index);
		}
		return result;
	}

	private static List<Integer> range(int startInclusive, int endExclusive) {
		List<Integer> values = new ArrayList<>(Math.max(0, endExclusive - startInclusive));
		for (int value = startInclusive; value < endExclusive; value++) {
			values.add(value);
		}
		return values;
	}

	private static boolean isBlank(Item item) {
		return text(item).isBlank();
	}

	private static String text(Item item) {
		return item.text() == null ? "" : item.text();
	}

	private static List<String> words(String text) {
		List<String> words = new ArrayList<>();
		for (String token : tokens(text.toLowerCase(Locale.ROOT))) {
			if (!token.isBlank()) {
				words.add(token);
			}
		}
		return words;
	}

	static List<String> tokens(String text) {
		List<String> tokens = new ArrayList<>();
		Matcher matcher = TOKEN.matcher(text);
		while (matcher.find()) {
			tokens.add(matcher.group());
		}
		return tokens;
	}
}
