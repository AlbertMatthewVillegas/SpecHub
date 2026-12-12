package com.example.server.access.dto;

/**
 * Whether the user can open a document, and their newest request for it, or null. It deliberately says nothing about
 * the document itself.
 */
public record OwnAccessResponse(boolean hasAccess, AccessRequestResponse request) {
}
