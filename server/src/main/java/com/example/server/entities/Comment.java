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
@Table(name = "comments")
@Getter
@Setter
@NoArgsConstructor
public class Comment {
	@Id
	private UUID id;
	private UUID documentId;
	private UUID commitId;
	private UUID blockId;
	private Integer anchorStart;
	private Integer anchorEnd;
	private UUID parentCommentId;
	private UUID authorId;
	private String body;
	private boolean isResolved;
	private UUID resolvedById;
	private Instant createdAt;
}
