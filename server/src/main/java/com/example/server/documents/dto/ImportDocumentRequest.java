package com.example.server.documents.dto;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import static com.example.server.entities.EntityEnums.FileFormat;

/**
 * Content converted from an imported file, saved as a new commit on the branch.
 *
 * @param collaborationSessionId the co-editing session the blocks come from (FR-1.2), or null when edited alone
 */
public record ImportDocumentRequest(
		UUID branchId,
		UUID baseCommitId,
		@NotNull(message = "Import format is required") FileFormat format,
		@NotBlank(message = "Imported file name is required") String fileName,
		@NotNull(message = "Document blocks are required")
		@Size(max = 5000, message = "A document can have no more than 5000 blocks")
		List<@NotNull(message = "Document blocks cannot be empty") @Valid DocumentBlockInput> blocks,
		UUID collaborationSessionId) {

	public ImportDocumentRequest(
			UUID branchId, UUID baseCommitId, FileFormat format, String fileName, List<DocumentBlockInput> blocks) {
		this(branchId, baseCommitId, format, fileName, blocks, null);
	}
}
