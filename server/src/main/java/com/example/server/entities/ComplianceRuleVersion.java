package com.example.server.entities;

import java.time.Instant;
import java.util.Map;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import static com.example.server.entities.EntityEnums.RuleSeverity;
import static com.example.server.entities.EntityEnums.RuleType;

@Entity
@Table(name = "compliance_rule_versions")
@Getter
@Setter
@NoArgsConstructor
public class ComplianceRuleVersion {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID ruleId;
	private int versionNumber;
	@Column(length = 120)
	private String name;
	@Column(length = 1000)
	private String description;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RuleType type;
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private Map<String, Object> config;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RuleSeverity severity;
	private boolean isEnabled;
	private UUID changedById;
	@Column(nullable = false)
	private Instant changedAt;
}
