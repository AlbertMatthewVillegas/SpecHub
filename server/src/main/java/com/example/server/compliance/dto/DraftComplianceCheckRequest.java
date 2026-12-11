package com.example.server.compliance.dto;

import java.util.List;

import static com.example.server.entities.EntityEnums.DocumentBlockType;

/**
 * Unsaved editor content to evaluate against a document's enabled compliance rules.
 * Blocks are in document order; result locations refer back to them by index.
 */
public record DraftComplianceCheckRequest(List<Block> blocks) {

	public record Block(DocumentBlockType type, String text, String clauseNumber) {
	}
}
