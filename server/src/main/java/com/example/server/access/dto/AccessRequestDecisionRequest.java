package com.example.server.access.dto;

import static com.example.server.entities.EntityEnums.AccessRequestStatus;

/** @param decision APPROVED or REJECTED */
public record AccessRequestDecisionRequest(AccessRequestStatus decision) {
}
