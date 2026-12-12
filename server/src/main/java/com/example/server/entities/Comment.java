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
@Table(name = "comments")
@Getter
@Setter
@NoArgsConstructor
public class Comment {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	private UUID commitId;
	private UUID blockId;
	private Integer anchorStart;
	private Integer anchorEnd;
	/** The text the comment was anchored to, kept so the anchor can be found again after edits. */
	@Column(length = 1000)
	private String anchorText;
	private UUID parentCommentId;
	@Column(nullable = false)
	private UUID authorId;
	@Column(nullable = false, length = 4000)
	private String body;
	private boolean isResolved;
	private UUID resolvedById;
	private Instant resolvedAt;
	@Column(nullable = false)
	private Instant createdAt;
}
