package com.example.server.documents.dto;

/**
 * A recorded export.
 *
 * @param warning set when the exported version is not the approved version (FR-2.7); also written into the file
 * @param content the file, Base64-encoded, for formats the server renders (PDF, Markdown). Null for DOCX,
 *     which the editor renders in the browser from the same version.
 */
public record ExportDocumentResponse(
		ImportExportRecordResponse record,
		String warning,
		String fileName,
		String contentType,
		String content) {
}
