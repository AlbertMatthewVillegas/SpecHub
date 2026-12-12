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

import static com.example.server.entities.EntityEnums.ChangeRequestStatus;

@Entity
@Table(name = "change_requests")
@Getter
@Setter
@NoArgsConstructor
public class ChangeRequest {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	@Column(nullable = false)
	private UUID sourceBranchId;
	@Column(nullable = false)
	private UUID targetBranchId;
	@Column(nullable = false, length = 160)
	private String title;
	@Column(length = 1000)
	private String description;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ChangeRequestStatus status;
	@Column(nullable = false)
	private UUID createdById;
	private UUID mergedCommitId;
	private UUID closedById;
	private Instant closedAt;
	/** Why it was rejected or withdrawn, or the merge commit's rationale (FR-4.6). */
	@Column(length = 1000)
	private String closingComment;
	/** The branch heads and their merge base when the request was closed: what was proposed, kept for the record. */
	private UUID closedSourceHeadCommitId;
	private UUID closedTargetHeadCommitId;
	private UUID closedBaseCommitId;
	@Column(nullable = false)
	private Instant createdAt;
	private Instant updatedAt;
}
