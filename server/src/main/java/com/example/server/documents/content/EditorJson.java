package com.example.server.documents.content;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Helpers for the editor's serialized nodes stored in block content. Blocks hold
 * {@code {"kind": "node", "node": {...}}} for a top-level node, or
 * {@code {"kind": "listitem", "list": {"listType": ..., "start": ...}, "node": {...}}} for one list item.
 */
public final class EditorJson {
	public static final int TEXT_FORMAT_BOLD = 1;
	public static final int TEXT_FORMAT_ITALIC = 1 << 1;
	public static final int TEXT_FORMAT_STRIKETHROUGH = 1 << 2;
	public static final int TEXT_FORMAT_UNDERLINE = 1 << 3;
	public static final int TEXT_FORMAT_CODE = 1 << 4;

	private EditorJson() {
	}

	public static Map<String, Object> node(Map<String, Object> editor) {
		return editor == null ? null : map(editor.get("node"));
	}

	public static Map<String, Object> list(Map<String, Object> editor) {
		return editor == null || !"listitem".equals(editor.get("kind")) ? null : map(editor.get("list"));
	}

	public static String type(Map<String, Object> node) {
		return node == null ? "" : string(node.get("type"));
	}

	public static List<Map<String, Object>> children(Map<String, Object> node) {
		if (node == null || !(node.get("children") instanceof List<?> list)) {
			return List.of();
		}
		List<Map<String, Object>> children = new ArrayList<>(list.size());
		for (Object child : list) {
			Map<String, Object> childMap = map(child);
			if (childMap != null) {
				children.add(childMap);
			}
		}
		return children;
	}

	public static String string(Object value) {
		return value instanceof String text ? text : "";
	}

	public static int integer(Object value, int fallback) {
		return value instanceof Number number ? number.intValue() : fallback;
	}

	@SuppressWarnings("unchecked")
	public static Map<String, Object> map(Object value) {
		return value instanceof Map<?, ?> map ? (Map<String, Object>) map : null;
	}

	/** Deep copy of a JSON value made of maps, lists and scalars. */
	@SuppressWarnings("unchecked")
	public static <T> T deepCopy(T value) {
		if (value instanceof Map<?, ?> map) {
			Map<String, Object> copy = new LinkedHashMap<>();
			map.forEach((key, entry) -> copy.put(String.valueOf(key), deepCopy(entry)));
			return (T) copy;
		}
		if (value instanceof List<?> list) {
			List<Object> copy = new ArrayList<>(list.size());
			list.forEach(entry -> copy.add(deepCopy(entry)));
			return (T) copy;
		}
		return value;
	}

	/** Deterministic JSON text (object keys sorted), used for content hashes and size limits. */
	public static String canonical(Object value) {
		StringBuilder out = new StringBuilder();
		writeCanonical(value, out);
		return out.toString();
	}

	private static void writeCanonical(Object value, StringBuilder out) {
		if (value == null) {
			out.append("null");
		} else if (value instanceof Map<?, ?> map) {
			Map<String, Object> sorted = new TreeMap<>();
			map.forEach((key, entry) -> sorted.put(String.valueOf(key), entry));
			out.append('{');
			boolean first = true;
			for (Map.Entry<String, Object> entry : sorted.entrySet()) {
				if (!first) {
					out.append(',');
				}
				first = false;
				writeString(entry.getKey(), out);
				out.append(':');
				writeCanonical(entry.getValue(), out);
			}
			out.append('}');
		} else if (value instanceof List<?> list) {
			out.append('[');
			for (int index = 0; index < list.size(); index++) {
				if (index > 0) {
					out.append(',');
				}
				writeCanonical(list.get(index), out);
			}
			out.append(']');
		} else if (value instanceof String text) {
			writeString(text, out);
		} else {
			out.append(value);
		}
	}

	private static void writeString(String text, StringBuilder out) {
		out.append('"');
		for (int index = 0; index < text.length(); index++) {
			char ch = text.charAt(index);
			switch (ch) {
				case '"' -> out.append("\\\"");
				case '\\' -> out.append("\\\\");
				case '\n' -> out.append("\\n");
				case '\r' -> out.append("\\r");
				case '\t' -> out.append("\\t");
				default -> {
					if (ch < 0x20) {
						out.append(String.format("\\u%04x", (int) ch));
					} else {
						out.append(ch);
					}
				}
			}
		}
		out.append('"');
	}
}
