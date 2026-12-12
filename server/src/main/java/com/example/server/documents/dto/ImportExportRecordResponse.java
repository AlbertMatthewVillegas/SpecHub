package com.example.server.documents.dto;

import java.time.Instant;
import java.util.UUID;

import com.example.server.entities.ImportExportRecord;

import static com.example.server.entities.EntityEnums.FileFormat;
import static com.example.server.entities.EntityEnums.ImportExportDirection;

public record ImportExportRecordResponse(
		UUID id,
		UUID documentId,
		UUID commitId,
		UUID userId,
		ImportExportDirection direction,
		FileFormat format,
		String fileName,
		boolean isApprovedVersion,
		Instant createdAt) {

	public static ImportExportRecordResponse from(ImportExportRecord record) {
		return new ImportExportRecordResponse(
				record.getId(),
				record.getDocumentId(),
				record.getCommitId(),
				record.getUserId(),
				record.getDirection(),
				record.getFormat(),
				record.getFileName(),
				Boolean.TRUE.equals(record.getIsApprovedVersion()),
				record.getCreatedAt());
	}
}
