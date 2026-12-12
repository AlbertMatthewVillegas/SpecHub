package com.example.server.documents.dto;

import java.util.Map;

import jakarta.validation.constraints.NotNull;

import static com.example.server.entities.EntityEnums.DocumentBlockType;

/**
 * One block of editor content, in document order.
 *
 * @param text plain text of the block; compliance checks, comments and exports read it
 * @param clauseNumber the clause number for {@code CLAUSE} blocks, for example "3.2.1"
 * @param depth nesting depth (0 at the top level), for list items and clauses
 * @param editor the editor's serialized node for this block, kept so the editor can rebuild it exactly
 */
public record DocumentBlockInput(
		@NotNull(message = "Every document block needs a type") DocumentBlockType type,
		String text,
		String clauseNumber,
		Integer depth,
		Map<String, Object> editor) {
}
