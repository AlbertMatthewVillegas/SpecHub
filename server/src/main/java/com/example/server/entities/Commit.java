package com.example.server.entities;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "commits")
@Getter
@Setter
@NoArgsConstructor
public class Commit {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	@Column(nullable = false)
	private UUID branchId;
	@JdbcTypeCode(SqlTypes.JSON)
	private List<UUID> parentCommitIds;
	@Column(nullable = false)
	private UUID authorId;
	@Column(nullable = false, length = 500)
	private String rationale;
	private boolean isRestore;
	private UUID restoredFromCommitId;
	private boolean isApproved;
	@Column(nullable = false, length = 64)
	private String contentHash;
	@Column(nullable = false)
	private Instant createdAt;
}
