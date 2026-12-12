package com.example.server.versioncontrol.diff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.example.server.entities.EntityEnums.DocumentBlockType;
import com.example.server.versioncontrol.diff.VersionDiff.Item;
import com.example.server.versioncontrol.diff.VersionDiff.MoveRole;
import com.example.server.versioncontrol.diff.VersionDiff.Row;
import com.example.server.versioncontrol.diff.VersionDiff.RowType;
import com.example.server.versioncontrol.diff.VersionDiff.Segment;
import com.example.server.versioncontrol.diff.VersionDiff.SegmentType;
import org.junit.jupiter.api.Test;

class VersionDiffTests {
	@Test
	void identicalVersionsAreUnchanged() {
		List<Item> version = items("Scope", "Delivery", "Payment");
		List<Row> rows = VersionDiff.diff(version, items("Scope", "Delivery", "Payment"));
		assertEquals(List.of(RowType.UNCHANGED, RowType.UNCHANGED, RowType.UNCHANGED), types(rows));
	}

	@Test
	void classifiesAddedDeletedModifiedAndMovedInDocumentOrder() {
		List<Item> from = items(
				"Scope of supply",
				"Deliver within 30 days of the order",
				"Payment is due in 60 days",
				"The supplier keeps records for audits",
				"Warranty lasts two years",
				"Disputes go to arbitration",
				"Governing law is Swiss law");
		List<Item> to = items(
				"Scope of supply",
				"Deliver within 45 business days of the order",
				"Warranty lasts two years",
				"Disputes go to arbitration",
				"Payment is due in 60 days",
				"Governing law is Swiss law",
				"Confidentiality applies to all drawings");

		List<Row> rows = VersionDiff.diff(from, to);

		assertEquals(List.of(
				RowType.UNCHANGED, RowType.MODIFIED, RowType.MOVED, RowType.DELETED,
				RowType.UNCHANGED, RowType.UNCHANGED, RowType.MOVED, RowType.UNCHANGED, RowType.ADDED), types(rows));
		assertEquals(MoveRole.FROM, rows.get(2).moveRole());
		assertEquals(MoveRole.TO, rows.get(6).moveRole());
		assertEquals(rows.get(2).moveId(), rows.get(6).moveId());
		assertEquals("The supplier keeps records for audits", rows.get(3).before().text());
		assertNull(rows.get(3).after());
		assertEquals("Confidentiality applies to all drawings", rows.get(8).after().text());
	}

	@Test
	void wordDiffShowsOnlyTheChangedWords() {
		List<Segment> segments = VersionDiff.wordDiff("Deliver within 30 days", "Deliver within 45 business days");
		assertEquals(List.of(
				new Segment(SegmentType.EQUAL, "Deliver within "),
				new Segment(SegmentType.DELETE, "30"),
				new Segment(SegmentType.INSERT, "45 business"),
				new Segment(SegmentType.EQUAL, " days")), segments);
	}

	@Test
	void sameTextWithNewFormattingIsAFormattingOnlyChange() {
		Item plain = item("Deliver on time", "plain");
		Item bold = item("Deliver on time", "bold");
		List<Row> rows = VersionDiff.diff(List.of(plain), List.of(bold));
		assertEquals(List.of(RowType.MODIFIED), types(rows));
		assertTrue(rows.get(0).formattingOnly());
		assertNull(rows.get(0).segments());
	}

	@Test
	void unrelatedReplacementIsADeleteAndAnAdd() {
		List<Row> rows = VersionDiff.diff(items("Payment in euros"), items("Termination with notice"));
		assertEquals(List.of(RowType.DELETED, RowType.ADDED), types(rows));
	}

	@Test
	void largeDocumentsStillAlign() {
		List<String> before = new ArrayList<>();
		for (int index = 0; index < 2500; index++) {
			before.add("Clause number " + index + " text");
		}
		List<String> after = new ArrayList<>(before);
		after.remove(10);
		after.add(2000, "A brand new obligation");
		List<Row> rows = VersionDiff.diff(items(before.toArray(String[]::new)), items(after.toArray(String[]::new)));
		assertEquals(1, rows.stream().filter(row -> row.type() == RowType.DELETED).count());
		assertEquals(1, rows.stream().filter(row -> row.type() == RowType.ADDED).count());
		assertEquals(2499, rows.stream().filter(row -> row.type() == RowType.UNCHANGED).count());
	}

	private static List<RowType> types(List<Row> rows) {
		return rows.stream().map(Row::type).toList();
	}

	private static List<Item> items(String... texts) {
		List<Item> items = new ArrayList<>();
		for (int index = 0; index < texts.length; index++) {
			items.add(new Item(UUID.randomUUID(), DocumentBlockType.PARAGRAPH, null, null, texts[index], "h:" + texts[index], index));
		}
		return items;
	}

	private static Item item(String text, String format) {
		return new Item(UUID.randomUUID(), DocumentBlockType.PARAGRAPH, null, null, text, format + ":" + text, 0);
	}
}
