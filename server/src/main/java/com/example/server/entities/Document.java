package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "documents")
@Getter
@Setter
@NoArgsConstructor
public class Document {
	@Id
	private UUID id;
	private String title;
	private UUID ownerId;
	private UUID defaultBranchId;
	private UUID approvedCommitId;
	private Instant createdAt;
	private Instant updatedAt;
}
