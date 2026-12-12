package com.example.server.collaboration.dto;

import java.util.UUID;

/** One open editor in a co-editing session. {@code color} is an index, distinct among the editors present. */
public record CollaboratorResponse(long clientId, UUID userId, String name, int color) {
}
