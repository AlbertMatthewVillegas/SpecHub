package com.example.server.entities;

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

import static com.example.server.entities.EntityEnums.CheckResultStatus;
import static com.example.server.entities.EntityEnums.RuleSeverity;

@Entity
@Table(name = "compliance_check_results")
@Getter
@Setter
@NoArgsConstructor
public class ComplianceCheckResult {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID runId;
	@Column(nullable = false)
	private UUID ruleVersionId;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CheckResultStatus status;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private RuleSeverity severity;
	private UUID blockId;
	private Integer locationStart;
	private Integer locationEnd;
	@Column(length = 1100)
	private String explanation;
}
