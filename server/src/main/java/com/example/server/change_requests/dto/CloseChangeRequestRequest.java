package com.example.server.change_requests.dto;

import jakarta.validation.constraints.Size;

/** Rejects or withdraws a change request, optionally saying why (FR-4.6). */
public record CloseChangeRequestRequest(
		@Size(max = 1000, message = "The reason must be no more than 1000 characters") String reason) {
}
