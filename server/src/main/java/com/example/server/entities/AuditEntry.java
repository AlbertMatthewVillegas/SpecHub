package com.example.server.entities;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PreRemove;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import static com.example.server.entities.EntityEnums.AuditAction;

/** One link of the audit trail. It has no setters: entries are never changed (FR-7.2). */
@Entity
@Table(name = "audit_entries")
@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditEntry {
	@Id
	private UUID id;
	private long sequence;
	private UUID actorId;
	@Enumerated(EnumType.STRING)
	private AuditAction action;
	private UUID documentId;
	private UUID commitId;
	private String targetType;
	private UUID targetId;
	private String result;
	@JdbcTypeCode(SqlTypes.JSON)
	private Map<String, Object> details;
	private Instant occurredAt;
	private String previousHash;
	private String entryHash;

	/** FR-7.2 (Must): Refuse to change or delete an entry; a database trigger does the same for other clients. */
	@PreUpdate
	@PreRemove
	void assertImmutable() {
		throw new IllegalStateException("Audit entries cannot be changed or deleted");
	}
}
