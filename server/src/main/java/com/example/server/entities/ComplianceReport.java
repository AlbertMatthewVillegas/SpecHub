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

import static com.example.server.entities.EntityEnums.ComplianceReportFormat;

@Entity
@Table(name = "compliance_reports")
@Getter
@Setter
@NoArgsConstructor
public class ComplianceReport {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	@Column(nullable = false)
	private UUID commitId;
	@Column(nullable = false)
	private UUID generatedById;
	private UUID approverId;
	private Instant approvedAt;
	private UUID checkRunId;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ComplianceReportFormat format;
	@Column(nullable = false)
	private Instant generatedAt;
}
