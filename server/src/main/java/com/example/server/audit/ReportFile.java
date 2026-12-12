package com.example.server.audit;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.example.server.documents.content.PdfRenderer;
import com.example.server.documents.dto.DocumentBlockResponse;

import static com.example.server.entities.EntityEnums.DocumentBlockType;

/** Builds the PDF and CSV files of reports and audit logs (FR-7.6). */
public final class ReportFile {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);
	private static final int MAX_CELL_LENGTH = 600;

	private final List<DocumentBlockResponse> blocks = new ArrayList<>();

	public static String time(Instant value) {
		return value == null ? "" : TIME.format(value);
	}

	/** RFC 4180 rows, with a byte order mark so that spreadsheets read the text as UTF-8. */
	public static byte[] csv(List<List<String>> rows) {
		return ("﻿" + rows.stream()
				.map(row -> row.stream().map(ReportFile::csvCell).collect(Collectors.joining(",")))
				.collect(Collectors.joining("\r\n", "", "\r\n"))).getBytes(StandardCharsets.UTF_8);
	}

	/** Users write some of the text, so a cell that a spreadsheet would run as a formula is marked as text. */
	private static String csvCell(String value) {
		String text = value == null ? "" : value;
		if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
			text = "'" + text;
		}
		return text.matches("(?s).*[\",\r\n].*") ? "\"" + text.replace("\"", "\"\"") + "\"" : text;
	}

	public ReportFile heading(String text) {
		return block(DocumentBlockType.HEADING, text, null);
	}

	public ReportFile paragraph(String text) {
		return block(DocumentBlockType.PARAGRAPH, text, null);
	}

	/** A table in the form the document editor uses, which is what the PDF renderer draws. */
	public ReportFile table(List<String> headers, List<List<String>> rows) {
		List<Map<String, Object>> tableRows = new ArrayList<>();
		tableRows.add(row(headers, 1));
		rows.forEach(row -> tableRows.add(row(row, 0)));
		return block(DocumentBlockType.TABLE, "",
				Map.of("kind", "node", "node", Map.of("type", "table", "children", tableRows)));
	}

	public byte[] pdf(String title, String label) {
		return PdfRenderer.render(title, label, blocks, null);
	}

	private static Map<String, Object> row(List<String> cells, int headerState) {
		return Map.of("type", "tablerow", "children", cells.stream()
				.map(cell -> Map.<String, Object>of("type", "tablecell", "headerState", headerState, "children",
						List.of(Map.of("type", "paragraph", "children", List.of(Map.of("type", "text", "text", shorten(cell)))))))
				.toList());
	}

	private static String shorten(String cell) {
		return cell == null ? "" : cell.length() <= MAX_CELL_LENGTH ? cell : cell.substring(0, MAX_CELL_LENGTH) + "...";
	}

	private ReportFile block(DocumentBlockType type, String text, Map<String, Object> editor) {
		blocks.add(new DocumentBlockResponse(UUID.randomUUID(), type, blocks.size(), null, text, null, editor));
		return this;
	}
}
