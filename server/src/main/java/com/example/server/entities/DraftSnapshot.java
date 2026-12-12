package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "draft_snapshots")
@Getter
@Setter
@NoArgsConstructor
public class DraftSnapshot {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	@Column(nullable = false)
	private UUID branchId;
	@Column(nullable = false)
	private UUID userId;
	/** The branch head the draft was edited from; a draft is stale once the branch moves past it. */
	private UUID baseCommitId;
	/** Serialized editor state (UTF-8 JSON). Named for the planned Yjs co-editing state. */
	@Lob
	private byte[] yjsState;
	@Column(nullable = false)
	private Instant savedAt;
}
