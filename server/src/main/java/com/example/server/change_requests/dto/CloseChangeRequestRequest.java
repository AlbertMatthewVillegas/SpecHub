package com.example.server.change_requests.dto;

/** Rejects or withdraws a change request, optionally saying why (FR-4.6). */
public record CloseChangeRequestRequest(String reason) {
}
