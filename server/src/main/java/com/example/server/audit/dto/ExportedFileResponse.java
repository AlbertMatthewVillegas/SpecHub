package com.example.server.audit.dto;

/** @param content the file, Base64-encoded */
public record ExportedFileResponse(String fileName, String contentType, String content) {
}
