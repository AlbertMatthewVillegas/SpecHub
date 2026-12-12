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

import static com.example.server.entities.EntityEnums.CheckTrigger;

@Entity
@Table(name = "compliance_check_runs")
@Getter
@Setter
@NoArgsConstructor
public class ComplianceCheckRun {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	@Column(nullable = false)
	private UUID commitId;
	private UUID changeRequestId;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CheckTrigger trigger;
	private UUID triggeredById;
	private boolean passedGating;
	@Column(nullable = false)
	private Instant startedAt;
	private Instant completedAt;
}
