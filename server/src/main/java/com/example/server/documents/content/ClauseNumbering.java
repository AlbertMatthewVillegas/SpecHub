package com.example.server.documents.content;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.server.documents.dto.DocumentBlockInput;

import static com.example.server.entities.EntityEnums.DocumentBlockType;

/**
 * Renumbers clauses whose number is typed at the start of their text ("3.2 The supplier shall...").
 * Numbers run through the whole document by depth: 1, 1.1, 1.2, 2, 2.1, ... where depth is the number
 * of parts in the clause's current number. Clauses in numbered lists are left alone: the list numbers them.
 */
public final class ClauseNumbering {
	/** Same shape the editor treats as a typed clause number. */
	private static final Pattern TYPED_NUMBER = Pattern.compile("^(\\s*)(\\d+(?:\\.\\d+)*)([.)]?\\s+)(?=\\S)");
	private static final int MAX_DEPTH = 10;

	private ClauseNumbering() {
	}

	/** Returns the blocks with typed clause numbers renumbered in sequence; unchanged blocks are returned as is. */
	public static List<DocumentBlockInput> renumber(List<DocumentBlockInput> blocks) {
		int[] counters = new int[MAX_DEPTH];
		List<DocumentBlockInput> result = new ArrayList<>(blocks.size());
		for (DocumentBlockInput block : blocks) {
			Matcher matcher = block.type() == DocumentBlockType.CLAUSE && block.text() != null
					? TYPED_NUMBER.matcher(block.text())
					: null;
			if (matcher == null || !matcher.find()) {
				result.add(block);
				continue;
			}
			String current = matcher.group(2);
			int depth = Math.min(current.split("\\.").length, MAX_DEPTH) - 1;
			counters[depth]++;
			for (int level = depth + 1; level < MAX_DEPTH; level++) {
				counters[level] = 0;
			}
			StringBuilder number = new StringBuilder();
			for (int level = 0; level <= depth; level++) {
				if (counters[level] == 0) {
					counters[level] = 1;
				}
				if (level > 0) {
					number.append('.');
				}
				number.append(counters[level]);
			}
			String renumbered = number.toString();
			if (renumbered.equals(current) && renumbered.equals(block.clauseNumber())) {
				result.add(block);
				continue;
			}
			String text = block.text().substring(0, matcher.start(2)) + renumbered + block.text().substring(matcher.end(2));
			result.add(new DocumentBlockInput(
					block.type(),
					text,
					renumbered,
					block.depth(),
					renumberEditorNode(block.editor(), current, renumbered)));
		}
		return result;
	}

	/**
	 * Rewrites the number in the block's first text node. If the number is split across text nodes the
	 * editor node is dropped, and the editor rebuilds the block from its plain text.
	 */
	private static Map<String, Object> renumberEditorNode(Map<String, Object> editor, String from, String to) {
		if (editor == null) {
			return null;
		}
		Map<String, Object> copy = EditorJson.deepCopy(editor);
		Map<String, Object> firstText = findFirstText(EditorJson.node(copy));
		if (firstText == null) {
			return null;
		}
		String text = EditorJson.string(firstText.get("text"));
		String leading = text.substring(0, text.length() - text.stripLeading().length());
		if (!text.startsWith(leading + from)) {
			return null;
		}
		firstText.put("text", leading + to + text.substring(leading.length() + from.length()));
		return copy;
	}

	private static Map<String, Object> findFirstText(Map<String, Object> node) {
		if (node == null) {
			return null;
		}
		if ("text".equals(EditorJson.type(node))) {
			return node;
		}
		for (Map<String, Object> child : EditorJson.children(node)) {
			Map<String, Object> found = findFirstText(child);
			if (found != null) {
				return found;
			}
		}
		return null;
	}
}
