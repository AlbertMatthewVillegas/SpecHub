package com.example.server.compliance.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static com.example.server.entities.EntityEnums.DocumentBlockType;

/**
 * Unsaved editor content to evaluate against a document's enabled compliance rules.
 * Blocks are in document order; result locations refer back to them by index.
 */
public record DraftComplianceCheckRequest(
		@NotNull(message = "Document blocks are required")
		@Size(max = 5000, message = "A document can have no more than 5000 blocks") List<@NotNull(message = "Document blocks cannot be empty") @Valid Block> blocks) {

	public record Block(@NotNull(message = "Every document block needs a type") DocumentBlockType type, String text, String clauseNumber) {
	}
}
