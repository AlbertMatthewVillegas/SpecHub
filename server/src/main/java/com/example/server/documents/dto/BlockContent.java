package com.example.server.documents.dto;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The JSON stored in {@code DocumentBlock.content}: {@code {"text": ..., "depth": ..., "editor": {...}}}.
 * Older or API-created blocks may hold a plain string, which reads as text with no editor node.
 */
public record BlockContent(String text, Integer depth, Map<String, Object> editor) {

	public static BlockContent of(Object content) {
		if (content instanceof String text) {
			return new BlockContent(text, null, null);
		}
		if (content instanceof Map<?, ?> map) {
			Object text = map.get("text");
			Object depth = map.get("depth");
			Object editor = map.get("editor");
			return new BlockContent(
					text instanceof String value ? value : "",
					depth instanceof Number number ? number.intValue() : null,
					editor instanceof Map<?, ?> editorMap ? castMap(editorMap) : null);
		}
		return new BlockContent("", null, null);
	}

	public Map<String, Object> toJson() {
		Map<String, Object> json = new LinkedHashMap<>();
		json.put("text", text == null ? "" : text);
		if (depth != null) {
			json.put("depth", depth);
		}
		if (editor != null) {
			json.put("editor", editor);
		}
		return json;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> castMap(Map<?, ?> map) {
		return (Map<String, Object>) map;
	}
}
