package com.example.server.audit;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static com.example.server.entities.EntityEnums.AuditAction;

/**
 * A significant action to record in the audit trail (FR-7.1).
 *
 * @param commitId the document version the action made or applied to, or null
 * @param summary what happened, in words
 * @param details further facts; values are stored as text, numbers and booleans
 */
public record AuditEvent(
		UUID actorId,
		AuditAction action,
		UUID documentId,
		UUID commitId,
		String targetType,
		UUID targetId,
		String result,
		String summary,
		Map<String, Object> details) {
	public static final String SUCCESS = "SUCCESS";
	/** The user was not allowed to do it. */
	public static final String DENIED = "DENIED";
	/** It was allowed, but could not be done, for example because a merge gate was not met. */
	public static final String FAILED = "FAILED";

	public static AuditEvent of(UUID actorId, AuditAction action, UUID documentId, String summary) {
		return new AuditEvent(actorId, action, documentId, null, null, null, SUCCESS, summary, Map.of());
	}

	public AuditEvent commit(UUID id) {
		return new AuditEvent(actorId, action, documentId, id, targetType, targetId, result, summary, details);
	}

	public AuditEvent target(String type, UUID id) {
		return new AuditEvent(actorId, action, documentId, commitId, type, id, result, summary, details);
	}

	public AuditEvent result(String value) {
		return new AuditEvent(actorId, action, documentId, commitId, targetType, targetId, value, summary, details);
	}

	/** Adds a detail; null values are left out. */
	public AuditEvent detail(String name, Object value) {
		if (value == null) {
			return this;
		}
		Map<String, Object> extended = new LinkedHashMap<>(details);
		extended.put(name, value);
		return new AuditEvent(actorId, action, documentId, commitId, targetType, targetId, result, summary, extended);
	}
}
