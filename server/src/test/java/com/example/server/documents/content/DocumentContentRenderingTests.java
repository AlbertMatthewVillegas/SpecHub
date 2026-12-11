package com.example.server.documents.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.example.server.documents.dto.DocumentBlockInput;
import com.example.server.documents.dto.DocumentBlockResponse;
import com.example.server.entities.EntityEnums.DocumentBlockType;
import org.junit.jupiter.api.Test;

class DocumentContentRenderingTests {

	@Test
	void renumberRunsTypedClausesInSequenceByDepth() {
		Map<String, Object> editor = Map.of("kind", "node", "node", Map.of("type", "paragraph", "children", List.of(
				Map.of("type", "text", "text", "4.7 Packaging", "format", 1))));
		DocumentBlockInput listClause = new DocumentBlockInput(DocumentBlockType.CLAUSE, "Numbered by list", "9", 0, null);
		List<DocumentBlockInput> result = ClauseNumbering.renumber(List.of(
				clause("1.1 First"),
				clause("2 Second"),
				clause("5.3 Third"),
				listClause,
				new DocumentBlockInput(DocumentBlockType.CLAUSE, "4.7 Packaging", "4.7", null, editor),
				clause("7) Fourth")));

		assertEquals("1.1 First", result.get(0).text());
		assertEquals("2 Second", result.get(1).text());
		assertEquals("2.1 Third", result.get(2).text());
		assertSame(listClause, result.get(3));
		assertEquals("2.2", result.get(4).clauseNumber());
		Map<?, ?> node = (Map<?, ?>) result.get(4).editor().get("node");
		Map<?, ?> text = (Map<?, ?>) ((List<?>) node.get("children")).get(0);
		assertEquals("2.2 Packaging", text.get("text"));
		assertEquals("3) Fourth", result.get(5).text());
	}

	@Test
	void renumberDropsEditorNodeWhenNumberIsSplitAcrossTextNodes() {
		Map<String, Object> editor = Map.of("kind", "node", "node", Map.of("type", "paragraph", "children", List.of(
				Map.of("type", "text", "text", "3."), Map.of("type", "text", "text", "1 Split"))));
		List<DocumentBlockInput> result = ClauseNumbering.renumber(List.of(
				new DocumentBlockInput(DocumentBlockType.CLAUSE, "3.1 Split", "3.1", null, editor)));

		assertEquals("1.1 Split", result.get(0).text());
		assertNull(result.get(0).editor());
	}

	@Test
	void markdownRendersHeadingsListsFormattingAndTables() {
		Map<String, Object> numbered = Map.of("listType", "number", "start", 1);
		Map<String, Object> bullet = Map.of("listType", "bullet");
		List<DocumentBlockResponse> blocks = List.of(
				response(DocumentBlockType.HEADING, "Scope", null, null, Map.of("kind", "node", "node",
						Map.of("type", "heading", "tag", "h2", "children", List.of(text("Scope", 0))))),
				response(DocumentBlockType.PARAGRAPH, "Must deliver", null, null, Map.of("kind", "node", "node",
						Map.of("type", "paragraph", "children", List.of(text("Must ", 1), text("deliver", 0))))),
				response(DocumentBlockType.CLAUSE, "First", "1", 0, Map.of("kind", "listitem", "list", numbered,
						"node", Map.of("type", "listitem", "children", List.of(text("First", 0))))),
				response(DocumentBlockType.CLAUSE, "Nested", "1.1", 1, Map.of("kind", "listitem", "list", numbered,
						"node", Map.of("type", "listitem", "children", List.of(text("Nested", 0))))),
				response(DocumentBlockType.PARAGRAPH, "Note", null, 0, Map.of("kind", "listitem", "list", bullet,
						"node", Map.of("type", "listitem", "children", List.of(text("Note_1", 2))))),
				response(DocumentBlockType.TABLE, "A B", null, null, Map.of("kind", "node", "node", Map.of(
						"type", "table", "children", List.of(
								row("Item", "Qty"),
								row("Bolt | nut", "4"))))));

		String markdown = MarkdownRenderer.render(blocks, null);

		assertEquals("""
				## Scope

				**Must** deliver

				1. First
				    1. Nested
				- *Note\\_1*

				| Item | Qty |
				| --- | --- |
				| Bolt \\| nut | 4 |
				""", markdown);
	}

	private static DocumentBlockInput clause(String text) {
		return new DocumentBlockInput(DocumentBlockType.CLAUSE, text, null, null, null);
	}

	private static DocumentBlockResponse response(
			DocumentBlockType type, String text, String clauseNumber, Integer depth, Map<String, Object> editor) {
		return new DocumentBlockResponse(UUID.randomUUID(), type, 0, clauseNumber, text, depth, editor);
	}

	private static Map<String, Object> text(String text, int format) {
		return Map.of("type", "text", "text", text, "format", format);
	}

	private static Map<String, Object> row(String... cells) {
		return Map.of("type", "tablerow", "children", List.of(cells).stream()
				.map(cell -> (Object) Map.of("type", "tablecell", "children", List.of(
						Map.of("type", "paragraph", "children", List.of(text(cell, 0))))))
				.toList());
	}
}
