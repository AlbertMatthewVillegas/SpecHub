package com.example.server.documents.dto;

import java.util.List;
import java.util.UUID;

import static com.example.server.entities.EntityEnums.FileFormat;

/**
 * Content converted from an imported file, saved as a new commit on the branch.
 *
 * @param collaborationSessionId the co-editing session the blocks come from (FR-1.2), or null when edited alone
 */
public record ImportDocumentRequest(
		UUID branchId,
		UUID baseCommitId,
		FileFormat format,
		String fileName,
		List<DocumentBlockInput> blocks,
		UUID collaborationSessionId) {

	public ImportDocumentRequest(
			UUID branchId, UUID baseCommitId, FileFormat format, String fileName, List<DocumentBlockInput> blocks) {
		this(branchId, baseCommitId, format, fileName, blocks, null);
	}
}
