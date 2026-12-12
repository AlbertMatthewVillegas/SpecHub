package com.example.server.access.dto;

import jakarta.validation.constraints.NotNull;

import static com.example.server.entities.EntityEnums.AccessRequestStatus;

/** @param decision APPROVED or REJECTED */
public record AccessRequestDecisionRequest(
		@NotNull(message = "Approve or reject the request") AccessRequestStatus decision) {
}
