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
	private UUID documentId;
	private UUID sourceBranchId;
	private UUID targetBranchId;
	private String title;
	@Column(length = 1000)
	private String description;
	@Enumerated(EnumType.STRING)
	private ChangeRequestStatus status;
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
	private Instant createdAt;
	private Instant updatedAt;
}
