package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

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
	private UUID documentId;
	private UUID branchId;
	private UUID userId;
	@Lob
	private byte[] yjsState;
	private Instant savedAt;
}
