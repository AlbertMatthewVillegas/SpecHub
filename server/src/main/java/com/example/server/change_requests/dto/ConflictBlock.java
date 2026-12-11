package com.example.server.change_requests.dto;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import com.example.server.entities.EntityEnums.DocumentBlockType;

/** A block shown in a merge conflict: enough to read and compare it. */
public record ConflictBlock(UUID id, DocumentBlockType type, String clauseNumber, String text, Integer depth) {

	/** As stored in a {@code MergeConflict}'s JSON columns. */
	public Map<String, Object> toMap() {
		Map<String, Object> map = new LinkedHashMap<>();
		map.put("id", id == null ? null : id.toString());
		map.put("type", type == null ? null : type.name());
		map.put("clauseNumber", clauseNumber);
		map.put("text", text);
		map.put("depth", depth);
		return map;
	}

	public static ConflictBlock fromMap(Object value) {
		if (!(value instanceof Map<?, ?> map)) {
			return new ConflictBlock(null, DocumentBlockType.PARAGRAPH, null, "", null);
		}
		Object id = map.get("id");
		Object type = map.get("type");
		Object depth = map.get("depth");
		DocumentBlockType blockType = DocumentBlockType.PARAGRAPH;
		if (type != null) {
			try {
				blockType = DocumentBlockType.valueOf(type.toString());
			} catch (IllegalArgumentException ignored) {
				// Unknown types are shown as paragraphs.
			}
		}
		return new ConflictBlock(
				id == null ? null : UUID.fromString(id.toString()),
				blockType,
				map.get("clauseNumber") == null ? null : map.get("clauseNumber").toString(),
				map.get("text") == null ? "" : map.get("text").toString(),
				depth instanceof Number number ? number.intValue() : null);
	}
}
