package com.example.server.documents.dto;

/** {@code resolved} defaults to true; false reopens the thread. */
public record ResolveCommentRequest(Boolean resolved) {
}
