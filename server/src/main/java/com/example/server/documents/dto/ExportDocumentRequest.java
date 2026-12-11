package com.example.server.documents.dto;

import java.util.UUID;

import static com.example.server.entities.EntityEnums.FileFormat;

/** {@code commitId} defaults to the head of the document's default branch. */
public record ExportDocumentRequest(FileFormat format, UUID commitId) {
}
