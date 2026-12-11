package com.example.server.documents.dto;

/** {@code changed} is false, and no commit is made, when every clause was already numbered in sequence. */
public record RenumberClausesResponse(boolean changed, DocumentContentResponse content) {
}
