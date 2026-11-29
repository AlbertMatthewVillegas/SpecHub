package com.example.server.entities;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import static com.example.server.entities.EntityEnums.AuditAction;

@Entity
@Table(name = "audit_entries")
@Getter
@Setter
@NoArgsConstructor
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
}
