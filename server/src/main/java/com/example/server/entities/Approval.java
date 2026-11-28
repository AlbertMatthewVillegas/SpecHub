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

import static com.example.server.entities.EntityEnums.ApprovalDecision;
import static com.example.server.entities.EntityEnums.Role;

@Entity
@Table(name = "approvals")
@Getter
@Setter
@NoArgsConstructor
public class Approval {
	@Id
	private UUID id;
	private UUID changeRequestId;
	private UUID approverId;
	@Enumerated(EnumType.STRING)
	private Role approverRole;
	@Enumerated(EnumType.STRING)
	private ApprovalDecision decision;
	private UUID atCommitId;
	private boolean isInvalidated;
	private String comment;
	private Instant createdAt;
}
