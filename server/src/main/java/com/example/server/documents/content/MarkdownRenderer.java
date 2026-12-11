package com.example.server.documents.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.example.server.documents.dto.DocumentBlockResponse;

import static com.example.server.entities.EntityEnums.DocumentBlockType;

/** Renders a version's blocks as GitHub-flavoured Markdown (FR-1.6). */
public final class MarkdownRenderer {
	private MarkdownRenderer() {
	}

	/** @param warning written as a quote at the top when the version is not the approved one, or null */
	public static String render(List<DocumentBlockResponse> blocks, String warning) {
		StringBuilder out = new StringBuilder();
		if (warning != null) {
			out.append("> **Warning:** ").append(escape(warning)).append("\n\n");
		}
		boolean previousWasListItem = false;
		for (DocumentBlockResponse block : blocks) {
			boolean isListItem = EditorJson.list(block.editor()) != null;
			String markdown = renderBlock(block);
			if (out.length() > 0) {
				out.append(isListItem && previousWasListItem ? "\n" : "\n\n");
			}
			out.append(markdown);
			previousWasListItem = isListItem;
		}
		if (out.length() > 0) {
			out.append('\n');
		}
		return out.toString();
	}

	private static String renderBlock(DocumentBlockResponse block) {
		Map<String, Object> node = EditorJson.node(block.editor());
		Map<String, Object> list = EditorJson.list(block.editor());
		String text = block.text() == null ? "" : block.text();

		if (list != null) {
			int depth = block.depth() == null ? 0 : Math.max(0, block.depth());
			String indent = "    ".repeat(depth);
			String listType = EditorJson.string(list.get("listType"));
			String marker = switch (listType) {
				case "number" -> lastPart(block.clauseNumber()) + ".";
				case "check" -> Boolean.TRUE.equals(node == null ? null : node.get("checked")) ? "- [x]" : "- [ ]";
				default -> "-";
			};
			String content = node == null ? escape(text) : inline(node, false);
			return indent + marker + " " + content.replace("\n", "\n" + indent + "    ");
		}

		if (node == null) {
			return switch (block.type()) {
				case HEADING -> "# " + escape(text);
				case CLAUSE -> withClauseNumber(block, escape(text));
				default -> escape(text);
			};
		}

		String type = EditorJson.type(node);
		return switch (type) {
			case "heading" -> "#".repeat(headingLevel(node)) + " " + inline(node, false).replace("\n", " ");
			case "quote" -> "> " + inline(node, false).replace("\n", "\n> ");
			case "code" -> "```" + EditorJson.string(node.get("language")) + "\n" + plainText(node) + "\n```";
			case "horizontalrule" -> "---";
			case "table" -> table(node);
			default -> block.type() == DocumentBlockType.CLAUSE
					? withClauseNumber(block, inline(node, false))
					: inline(node, false);
		};
	}

	private static String withClauseNumber(DocumentBlockResponse block, String markdown) {
		String number = block.clauseNumber();
		if (number == null || block.text() == null || block.text().stripLeading().startsWith(number)) {
			return markdown;
		}
		return "**" + number + "** " + markdown;
	}

	private static String table(Map<String, Object> node) {
		List<List<String>> rows = new ArrayList<>();
		int columns = 0;
		for (Map<String, Object> row : EditorJson.children(node)) {
			List<String> cells = new ArrayList<>();
			for (Map<String, Object> cell : EditorJson.children(row)) {
				List<String> paragraphs = new ArrayList<>();
				for (Map<String, Object> paragraph : EditorJson.children(cell)) {
					paragraphs.add(inline(paragraph, true));
				}
				cells.add(String.join("<br>", paragraphs).replace("|", "\\|"));
			}
			columns = Math.max(columns, cells.size());
			rows.add(cells);
		}
		if (rows.isEmpty() || columns == 0) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		for (int index = 0; index < rows.size(); index++) {
			List<String> cells = rows.get(index);
			while (cells.size() < columns) {
				cells.add("");
			}
			out.append("| ").append(String.join(" | ", cells)).append(" |");
			if (index == 0) {
				out.append("\n|").append(" --- |".repeat(columns));
			}
			if (index < rows.size() - 1) {
				out.append('\n');
			}
		}
		return out.toString();
	}

	/** Inline Markdown for a node's children. In table cells, line breaks become {@code <br>}. */
	static String inline(Map<String, Object> node, boolean inTable) {
		StringBuilder out = new StringBuilder();
		for (Map<String, Object> child : EditorJson.children(node)) {
			String type = EditorJson.type(child);
			switch (type) {
				case "text", "code-highlight" -> out.append(formatText(child));
				case "linebreak" -> out.append(inTable ? "<br>" : "  \n");
				case "tab" -> out.append('\t');
				case "link", "autolink" -> out.append('[').append(inline(child, inTable)).append("](")
						.append(EditorJson.string(child.get("url")).replace(")", "%29").replace(" ", "%20"))
						.append(')');
				case "list" -> {
					// A nested list inside a list item is a separate block.
				}
				default -> out.append(inline(child, inTable));
			}
		}
		return out.toString();
	}

	private static String formatText(Map<String, Object> textNode) {
		String text = EditorJson.string(textNode.get("text"));
		int format = EditorJson.integer(textNode.get("format"), 0);
		if (text.isBlank() || format == 0) {
			return (format & EditorJson.TEXT_FORMAT_CODE) != 0 ? text : escape(text);
		}
		String core = text.strip();
		String leading = text.substring(0, text.indexOf(core));
		String trailing = text.substring(leading.length() + core.length());
		String formatted;
		if ((format & EditorJson.TEXT_FORMAT_CODE) != 0) {
			String fence = core.contains("`") ? "``" : "`";
			formatted = fence + core + fence;
		} else {
			formatted = escape(core);
		}
		if ((format & EditorJson.TEXT_FORMAT_STRIKETHROUGH) != 0) {
			formatted = "~~" + formatted + "~~";
		}
		if ((format & EditorJson.TEXT_FORMAT_ITALIC) != 0) {
			formatted = "*" + formatted + "*";
		}
		if ((format & EditorJson.TEXT_FORMAT_BOLD) != 0) {
			formatted = "**" + formatted + "**";
		}
		return leading + formatted + trailing;
	}

	private static String plainText(Map<String, Object> node) {
		StringBuilder out = new StringBuilder();
		for (Map<String, Object> child : EditorJson.children(node)) {
			String type = EditorJson.type(child);
			if ("linebreak".equals(type)) {
				out.append('\n');
			} else if (child.get("text") instanceof String text) {
				out.append(text);
			} else {
				out.append(plainText(child));
			}
		}
		return out.toString();
	}

	private static int headingLevel(Map<String, Object> node) {
		String tag = EditorJson.string(node.get("tag"));
		if (tag.length() == 2 && tag.charAt(0) == 'h' && Character.isDigit(tag.charAt(1))) {
			return Math.max(1, Math.min(6, tag.charAt(1) - '0'));
		}
		return 1;
	}

	private static String lastPart(String clauseNumber) {
		if (clauseNumber == null || clauseNumber.isBlank()) {
			return "1";
		}
		String[] parts = clauseNumber.split("\\.");
		return parts[parts.length - 1];
	}

	static String escape(String text) {
		StringBuilder out = new StringBuilder(text.length());
		for (int index = 0; index < text.length(); index++) {
			char ch = text.charAt(index);
			if ("\\`*_[]<>#~".indexOf(ch) >= 0) {
				out.append('\\');
			}
			out.append(ch);
		}
		return out.toString();
	}
}
