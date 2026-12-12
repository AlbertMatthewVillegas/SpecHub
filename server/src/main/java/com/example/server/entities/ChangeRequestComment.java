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
@Table(name = "change_request_comments")
@Getter
@Setter
@NoArgsConstructor
public class ChangeRequestComment {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID changeRequestId;
	private UUID diffEntryId;
	/** The changed block commented on, with the commit it is in; both null for a comment on the whole request. */
	private UUID blockId;
	private UUID commitId;
	@Column(length = 1000)
	private String anchorText;
	@Column(nullable = false)
	private UUID authorId;
	@Column(nullable = false, length = 4000)
	private String body;
	@Column(nullable = false)
	private Instant createdAt;
}
