package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import static com.example.server.entities.EntityEnums.RuleSeverity;
import static com.example.server.entities.EntityEnums.RuleType;

@Entity
@Table(name = "compliance_rules")
@Getter
@Setter
@NoArgsConstructor
public class ComplianceRule {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	@Column(nullable = false, length = 120)
	private String name;
	@Column(length = 1000)
	private String description;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RuleType type;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RuleSeverity severity;
	private boolean isEnabled;
	private UUID currentVersionId;
	private UUID createdById;
	@Column(nullable = false)
	private Instant createdAt;
}
