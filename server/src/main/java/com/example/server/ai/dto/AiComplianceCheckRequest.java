package com.example.server.ai.dto;

import java.util.List;

import com.example.server.compliance.dto.DraftComplianceCheckRequest.Block;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The editor's content to check.
 *
 * @param focus what to look for, in the user's words; optional
 */
public record AiComplianceCheckRequest(
		@NotEmpty(message = "The document has no text to check")
		@Size(max = 5000, message = "A document can have no more than 5000 blocks")
		List<@NotNull(message = "Document blocks cannot be empty") @Valid Block> blocks,
		@Size(max = 1000, message = "What to look for must be no more than 1000 characters") String focus) {
}
