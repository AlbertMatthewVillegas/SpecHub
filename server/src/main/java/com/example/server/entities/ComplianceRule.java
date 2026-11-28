package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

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
	private UUID documentId;
	private String name;
	private String description;
	@Enumerated(EnumType.STRING)
	private RuleType type;
	@Enumerated(EnumType.STRING)
	private RuleSeverity severity;
	private boolean isEnabled;
	private UUID currentVersionId;
	private UUID createdById;
	private Instant createdAt;
}
