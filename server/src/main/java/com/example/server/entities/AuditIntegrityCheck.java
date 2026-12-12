package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "audit_integrity_checks")
@Getter
@Setter
@NoArgsConstructor
public class AuditIntegrityCheck {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID runById;
	private long fromSequence;
	private long toSequence;
	private boolean isValid;
	private Long firstBrokenSequence;
	@Column(nullable = false)
	private Instant ranAt;
}
