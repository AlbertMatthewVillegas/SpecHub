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
@Table(name = "branches")
@Getter
@Setter
@NoArgsConstructor
public class Branch {
	@Id
	private UUID id;
	private UUID documentId;
	private String name;
	private UUID headCommitId;
	private UUID createdById;
	private Instant createdAt;
	private boolean isDeleted;
}
