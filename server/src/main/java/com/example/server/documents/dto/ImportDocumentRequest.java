package com.example.server.documents.dto;

import java.util.List;
import java.util.UUID;

import static com.example.server.entities.EntityEnums.FileFormat;

/** Content converted from an imported file, saved as a new commit on the branch. */
public record ImportDocumentRequest(
		UUID branchId,
		UUID baseCommitId,
		FileFormat format,
		String fileName,
		List<DocumentBlockInput> blocks) {
}
