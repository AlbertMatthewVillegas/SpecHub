package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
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
	@Column(nullable = false)
	private UUID documentId;
	@Column(nullable = false, length = 100)
	private String name;
	@Column(nullable = false)
	private UUID headCommitId;
	@Column(nullable = false)
	private UUID createdById;
	@Column(nullable = false)
	private Instant createdAt;
	private boolean isDeleted;
}
