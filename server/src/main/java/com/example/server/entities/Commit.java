package com.example.server.entities;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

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
	private UUID documentId;
	private UUID branchId;
	@JdbcTypeCode(SqlTypes.JSON)
	private List<UUID> parentCommitIds;
	private UUID authorId;
	private String rationale;
	private boolean isRestore;
	private UUID restoredFromCommitId;
	private boolean isApproved;
	private String contentHash;
	private Instant createdAt;
}
