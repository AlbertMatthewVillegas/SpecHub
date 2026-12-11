package com.example.server.change_requests.merge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

class ThreeWayMergeTests {
	private final ThreeWayMerge<String> merger = new ThreeWayMerge<>(Function.identity());

	@Test
	void takesWhicheverSideChangedEachPart() {
		List<String> base = List.of("scope", "delivery", "payment", "warranty");
		List<String> source = List.of("scope", "delivery in 45 days", "payment", "warranty");
		List<String> target = List.of("scope", "delivery", "payment", "warranty for 2 years", "law");

		assertEquals(List.of("scope", "delivery in 45 days", "payment", "warranty for 2 years", "law"),
				settledOnly(merger.merge(base, source, target)));
	}

	@Test
	void theSameChangeOnBothSidesIsTakenOnce() {
		List<String> base = List.of("a", "b", "c");
		List<String> both = List.of("a", "b2", "c");
		assertEquals(both, settledOnly(merger.merge(base, both, both)));
		assertEquals(List.of("a", "c"), settledOnly(merger.merge(base, List.of("a", "c"), List.of("a", "c"))));
	}

	@Test
	void differentChangesToTheSameBlockConflict() {
		List<ThreeWayMerge.Chunk<String>> chunks = merger.merge(
				List.of("scope", "delivery", "payment"),
				List.of("scope", "delivery in 45 days", "payment"),
				List.of("scope", "delivery in 10 days", "payment"));

		assertEquals(3, chunks.size());
		ThreeWayMerge.Conflict<String> conflict = assertInstanceOf(ThreeWayMerge.Conflict.class, chunks.get(1));
		assertEquals(0, conflict.index());
		assertEquals(List.of("delivery"), conflict.base());
		assertEquals(List.of("delivery in 45 days"), conflict.source());
		assertEquals(List.of("delivery in 10 days"), conflict.target());
	}

	@Test
	void insertionsAtTheSamePlaceAndEditsOfDeletedBlocksConflict() {
		List<ThreeWayMerge.Chunk<String>> inserted = merger.merge(
				List.of("a", "b"), List.of("a", "mine", "b"), List.of("a", "theirs", "b"));
		assertEquals(1, inserted.stream().filter(ThreeWayMerge.Conflict.class::isInstance).count());

		List<ThreeWayMerge.Chunk<String>> deleted = merger.merge(
				List.of("a", "b", "c"), List.of("a", "c"), List.of("a", "b edited", "c"));
		ThreeWayMerge.Conflict<String> conflict = (ThreeWayMerge.Conflict<String>) deleted.stream()
				.filter(ThreeWayMerge.Conflict.class::isInstance).findFirst().orElseThrow();
		assertEquals(List.of(), conflict.source());
		assertEquals(List.of("b edited"), conflict.target());
	}

	@SuppressWarnings("unchecked")
	private static List<String> settledOnly(List<ThreeWayMerge.Chunk<String>> chunks) {
		List<String> result = new ArrayList<>();
		for (ThreeWayMerge.Chunk<String> chunk : chunks) {
			ThreeWayMerge.Settled<String> settled = assertInstanceOf(ThreeWayMerge.Settled.class, chunk);
			result.addAll(settled.blocks());
		}
		return result;
	}
}
