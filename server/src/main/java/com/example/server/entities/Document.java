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
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "documents")
@Getter
@Setter
@NoArgsConstructor
public class Document {
	@Id
	private UUID id;
	@Column(nullable = false, length = 120)
	private String title;
	@Column(length = 1000)
	private String description;
	@Column(nullable = false)
	private UUID ownerId;
	@Column(nullable = false)
	private UUID defaultBranchId;
	/** The document's single approved, official version (FR-2.6); null until one is set. */
	private UUID approvedCommitId;
	private UUID approvedById;
	private Instant approvedAt;
	@Column(nullable = false)
	private Instant createdAt;
	@Column(nullable = false)
	private Instant updatedAt;
	/** NFR-SEC.7: administrators can turn AI features off, so that none of the document's text is sent to the AI. */
	@ColumnDefault("true")
	@Column(nullable = false)
	private boolean aiEnabled = true;
}
