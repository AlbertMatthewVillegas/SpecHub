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
	private String description;
	@Enumerated(EnumType.STRING)
	private ChangeRequestStatus status;
	private UUID createdById;
	private UUID mergedCommitId;
	private UUID closedById;
	private Instant closedAt;
	private Instant createdAt;
	private Instant updatedAt;
}
