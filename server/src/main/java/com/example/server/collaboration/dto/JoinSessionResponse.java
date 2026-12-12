package com.example.server.collaboration.dto;

import java.time.Instant;

/** A single-use ticket for opening the co-editing WebSocket. */
public record JoinSessionResponse(String ticket, Instant expiresAt) {
}
