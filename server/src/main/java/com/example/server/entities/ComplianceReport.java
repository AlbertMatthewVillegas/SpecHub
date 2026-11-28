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

import static com.example.server.entities.EntityEnums.ComplianceReportFormat;

@Entity
@Table(name = "compliance_reports")
@Getter
@Setter
@NoArgsConstructor
public class ComplianceReport {
	@Id
	private UUID id;
	private UUID documentId;
	private UUID commitId;
	private UUID generatedById;
	private UUID approverId;
	private Instant approvedAt;
	private UUID checkRunId;
	@Enumerated(EnumType.STRING)
	private ComplianceReportFormat format;
	private Instant generatedAt;
}
