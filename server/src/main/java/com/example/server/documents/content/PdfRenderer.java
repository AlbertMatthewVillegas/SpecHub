package com.example.server.documents.content;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.example.server.documents.dto.DocumentBlockResponse;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/**
 * Renders a version's blocks as a PDF (FR-1.6). Uses the standard PDF fonts, so characters outside
 * Windows-1252 are shown as "?". When {@code warning} is set it is printed at the top of every page (FR-2.7).
 */
public final class PdfRenderer {
	private static final PDRectangle PAGE_SIZE = PDRectangle.A4;
	private static final float MARGIN = 56;
	private static final float HEADER_HEIGHT = 28;
	private static final float FOOTER_HEIGHT = 24;
	private static final float BODY_SIZE = 11;
	private static final float LINE_SPACING = 1.35f;
	private static final float INDENT = 18;
	private static final float CELL_PADDING = 4;
	private static final Color TEXT_COLOR = new Color(0x24, 0x23, 0x28);
	private static final Color MUTED_COLOR = new Color(0x77, 0x74, 0x7b);
	private static final Color WARNING_COLOR = new Color(0xb4, 0x23, 0x18);
	private static final Color RULE_COLOR = new Color(0xc9, 0xc7, 0xcc);

	private final PDDocument document = new PDDocument();
	private final PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
	private final PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
	private final PDFont italic = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);
	private final PDFont mono = new PDType1Font(Standard14Fonts.FontName.COURIER);
	private final Map<PDFont, Map<Character, Boolean>> encodable = new HashMap<>();
	private final String header;
	private final String warning;
	private final List<PDPage> pages = new ArrayList<>();
	private PDPageContentStream stream;
	private float cursorY;

	private PdfRenderer(String header, String warning) {
		this.header = header;
		this.warning = warning;
	}

	/**
	 * @param title shown with {@code versionLabel} in each page's header
	 * @param warning printed on every page when the version is not the approved one, or null
	 */
	public static byte[] render(String title, String versionLabel, List<DocumentBlockResponse> blocks, String warning) {
		PdfRenderer renderer = new PdfRenderer(title + "  —  " + versionLabel, warning);
		try {
			return renderer.write(title, blocks);
		} catch (IOException exception) {
			throw new UncheckedIOException("Unable to render PDF", exception);
		}
	}

	private byte[] write(String title, List<DocumentBlockResponse> blocks) throws IOException {
		try (document) {
			PDDocumentInformation information = document.getDocumentInformation();
			information.setTitle(title);
			information.setCreator("SpecHub");
			newPage();
			for (DocumentBlockResponse block : blocks) {
				writeBlock(block);
			}
			stream.close();
			writePageChrome();
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			document.save(out);
			return out.toByteArray();
		}
	}

	private void writeBlock(DocumentBlockResponse block) throws IOException {
		Map<String, Object> node = EditorJson.node(block.editor());
		Map<String, Object> list = EditorJson.list(block.editor());
		String type = EditorJson.type(node);
		String text = block.text() == null ? "" : block.text();

		if (list != null) {
			int depth = block.depth() == null ? 0 : Math.max(0, Math.min(8, block.depth()));
			String marker = switch (EditorJson.string(list.get("listType"))) {
				case "number" -> (block.clauseNumber() == null ? "" : block.clauseNumber()) + ".";
				case "check" -> Boolean.TRUE.equals(node == null ? null : node.get("checked")) ? "[x]" : "[ ]";
				default -> "•";
			};
			paragraph(text, regular, BODY_SIZE, TEXT_COLOR, INDENT * depth, marker, 3);
			return;
		}
		switch (type) {
			case "heading" -> {
				float size = switch (EditorJson.string(node.get("tag"))) {
					case "h1" -> 20;
					case "h2" -> 16;
					case "h3" -> 14;
					default -> 12;
				};
				paragraph(text, bold, size, TEXT_COLOR, 0, null, size * 0.9f);
			}
			case "quote" -> paragraph(text, italic, BODY_SIZE, MUTED_COLOR, INDENT, null, 6);
			case "code" -> paragraph(text, mono, 9.5f, TEXT_COLOR, INDENT / 2, null, 6);
			case "horizontalrule" -> horizontalRule();
			case "table" -> table(node);
			default -> {
				if (node == null && block.type() == com.example.server.entities.EntityEnums.DocumentBlockType.HEADING) {
					paragraph(text, bold, 16, TEXT_COLOR, 0, null, 14);
				} else {
					String marker = null;
					if (block.type() == com.example.server.entities.EntityEnums.DocumentBlockType.CLAUSE
							&& block.clauseNumber() != null
							&& !text.stripLeading().startsWith(block.clauseNumber())) {
						marker = block.clauseNumber();
					}
					paragraph(text, regular, BODY_SIZE, TEXT_COLOR, 0, marker, 6);
				}
			}
		}
	}

	private void paragraph(String text, PDFont font, float size, Color color, float indent, String marker, float spaceBefore)
			throws IOException {
		float leading = size * LINE_SPACING;
		float markerWidth = 0;
		if (marker != null) {
			markerWidth = Math.max(INDENT, width(regular, sanitize(regular, marker), size) + 6);
		}
		float textX = MARGIN + indent + markerWidth;
		float available = PAGE_SIZE.getWidth() - MARGIN - textX;
		List<String> lines = wrap(text, font, size, available);
		if (lines.isEmpty()) {
			lines = List.of("");
		}
		cursorY -= spaceBefore;
		for (int index = 0; index < lines.size(); index++) {
			ensureSpace(leading);
			cursorY -= leading;
			if (index == 0 && marker != null) {
				showText(regular, size, color, MARGIN + indent, cursorY, sanitize(regular, marker));
			}
			showText(font, size, color, textX, cursorY, lines.get(index));
		}
	}

	private void horizontalRule() throws IOException {
		ensureSpace(16);
		cursorY -= 10;
		stream.setStrokingColor(RULE_COLOR);
		stream.setLineWidth(0.75f);
		stream.moveTo(MARGIN, cursorY);
		stream.lineTo(PAGE_SIZE.getWidth() - MARGIN, cursorY);
		stream.stroke();
		cursorY -= 6;
	}

	private void table(Map<String, Object> node) throws IOException {
		List<List<String>> rows = new ArrayList<>();
		List<Boolean> headerRows = new ArrayList<>();
		int columns = 0;
		for (Map<String, Object> row : EditorJson.children(node)) {
			List<String> cells = new ArrayList<>();
			boolean header = true;
			for (Map<String, Object> cell : EditorJson.children(row)) {
				List<String> paragraphs = new ArrayList<>();
				for (Map<String, Object> paragraph : EditorJson.children(cell)) {
					paragraphs.add(plainText(paragraph));
				}
				cells.add(String.join("\n", paragraphs));
				header &= EditorJson.integer(cell.get("headerState"), 0) != 0;
			}
			columns = Math.max(columns, cells.size());
			rows.add(cells);
			headerRows.add(header && !cells.isEmpty());
		}
		if (columns == 0) {
			return;
		}
		float tableWidth = PAGE_SIZE.getWidth() - 2 * MARGIN;
		float columnWidth = tableWidth / columns;
		float leading = BODY_SIZE * LINE_SPACING;
		cursorY -= 8;
		for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
			PDFont font = headerRows.get(rowIndex) ? bold : regular;
			List<List<String>> cellLines = new ArrayList<>();
			int maxLines = 1;
			for (int column = 0; column < columns; column++) {
				String cellText = column < rows.get(rowIndex).size() ? rows.get(rowIndex).get(column) : "";
				List<String> lines = wrap(cellText, font, BODY_SIZE, columnWidth - 2 * CELL_PADDING);
				cellLines.add(lines);
				maxLines = Math.max(maxLines, lines.size());
			}
			float rowHeight = maxLines * leading + 2 * CELL_PADDING;
			ensureSpace(Math.min(rowHeight, bodyHeight()));
			float top = cursorY;
			for (int column = 0; column < columns; column++) {
				float x = MARGIN + column * columnWidth;
				stream.setStrokingColor(RULE_COLOR);
				stream.setLineWidth(0.75f);
				stream.addRect(x, top - rowHeight, columnWidth, rowHeight);
				stream.stroke();
				float lineY = top - CELL_PADDING;
				for (String line : cellLines.get(column)) {
					lineY -= leading;
					showText(font, BODY_SIZE, TEXT_COLOR, x + CELL_PADDING, lineY + leading * 0.25f, line);
				}
			}
			cursorY = top - rowHeight;
		}
	}

	private static String plainText(Map<String, Object> node) {
		StringBuilder out = new StringBuilder();
		for (Map<String, Object> child : EditorJson.children(node)) {
			if ("linebreak".equals(EditorJson.type(child))) {
				out.append('\n');
			} else if (child.get("text") instanceof String text) {
				out.append(text);
			} else {
				out.append(plainText(child));
			}
		}
		return out.toString();
	}

	private List<String> wrap(String text, PDFont font, float size, float maxWidth) throws IOException {
		List<String> lines = new ArrayList<>();
		for (String rawLine : text.replace("\t", "    ").split("\n", -1)) {
			String line = sanitize(font, rawLine);
			if (line.isEmpty()) {
				lines.add("");
				continue;
			}
			StringBuilder current = new StringBuilder();
			for (String word : line.split("(?<= )")) {
				String candidate = current + word;
				if (width(font, candidate.stripTrailing(), size) <= maxWidth) {
					current.append(word);
					continue;
				}
				if (current.length() > 0) {
					lines.add(current.toString().stripTrailing());
					current.setLength(0);
				}
				// Break words wider than a whole line.
				String remaining = word;
				while (width(font, remaining.stripTrailing(), size) > maxWidth && remaining.length() > 1) {
					int cut = remaining.length() - 1;
					while (cut > 1 && width(font, remaining.substring(0, cut), size) > maxWidth) {
						cut--;
					}
					lines.add(remaining.substring(0, cut));
					remaining = remaining.substring(cut);
				}
				current.append(remaining);
			}
			if (current.length() > 0) {
				lines.add(current.toString().stripTrailing());
			}
		}
		return lines;
	}

	private float width(PDFont font, String text, float size) throws IOException {
		return font.getStringWidth(text) / 1000 * size;
	}

	/** Replaces characters the standard fonts cannot encode with "?" and drops control characters. */
	private String sanitize(PDFont font, String text) {
		Map<Character, Boolean> cache = encodable.computeIfAbsent(font, ignored -> new HashMap<>());
		StringBuilder out = new StringBuilder(text.length());
		for (int index = 0; index < text.length(); index++) {
			char ch = text.charAt(index);
			if (Character.isISOControl(ch)) {
				continue;
			}
			if (ch == ' ') {
				ch = ' ';
			}
			boolean canEncode = cache.computeIfAbsent(ch, value -> {
				try {
					font.encode(String.valueOf(value));
					return true;
				} catch (IOException | IllegalArgumentException exception) {
					return false;
				}
			});
			out.append(canEncode ? ch : '?');
		}
		return out.toString();
	}

	private void showText(PDFont font, float size, Color color, float x, float y, String text) throws IOException {
		if (text.isEmpty()) {
			return;
		}
		stream.beginText();
		stream.setFont(font, size);
		stream.setNonStrokingColor(color);
		stream.newLineAtOffset(x, y);
		stream.showText(text);
		stream.endText();
	}

	private float bodyTop() {
		return PAGE_SIZE.getHeight() - MARGIN - HEADER_HEIGHT;
	}

	private float bodyHeight() {
		return bodyTop() - MARGIN - FOOTER_HEIGHT;
	}

	private void ensureSpace(float height) throws IOException {
		if (cursorY - height < MARGIN + FOOTER_HEIGHT) {
			stream.close();
			newPage();
		}
	}

	private void newPage() throws IOException {
		PDPage page = new PDPage(PAGE_SIZE);
		document.addPage(page);
		pages.add(page);
		stream = new PDPageContentStream(document, page);
		cursorY = bodyTop();
	}

	/** Header, warning and page numbers, drawn once the page count is known. */
	private void writePageChrome() throws IOException {
		for (int index = 0; index < pages.size(); index++) {
			try (PDPageContentStream chrome = new PDPageContentStream(
					document, pages.get(index), PDPageContentStream.AppendMode.APPEND, true, true)) {
				stream = chrome;
				float headerY = PAGE_SIZE.getHeight() - MARGIN;
				String headerText = sanitize(regular, header);
				List<String> headerLines = wrap(headerText, regular, 8.5f, PAGE_SIZE.getWidth() - 2 * MARGIN);
				showText(regular, 8.5f, MUTED_COLOR, MARGIN, headerY, headerLines.isEmpty() ? "" : headerLines.get(0));
				if (warning != null) {
					showText(bold, 8.5f, WARNING_COLOR, MARGIN, headerY - 12, sanitize(bold, "WARNING: " + warning));
				}
				String pageLabel = "Page " + (index + 1) + " of " + pages.size();
				float labelWidth = width(regular, pageLabel, 8.5f);
				showText(regular, 8.5f, MUTED_COLOR, PAGE_SIZE.getWidth() - MARGIN - labelWidth, MARGIN - 8, pageLabel);
			}
		}
	}
}
