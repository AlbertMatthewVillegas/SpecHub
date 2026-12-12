package com.example.server.audit.dto;

import java.time.Instant;
import java.util.UUID;

import static com.example.server.entities.EntityEnums.AuditAction;

/** @param versionRationale the change description of the version the entry is about, or null */
public record AuditEntryResponse(
		UUID id,
		long sequence,
		UUID actorId,
		String actorName,
		String actorEmail,
		AuditAction action,
		UUID documentId,
		UUID commitId,
		String versionRationale,
		String result,
		String summary,
		Instant occurredAt,
		String previousHash,
		String entryHash) {
}
