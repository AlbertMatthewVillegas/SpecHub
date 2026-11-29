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
@Table(name = "change_request_comments")
@Getter
@Setter
@NoArgsConstructor
public class ChangeRequestComment {
	@Id
	private UUID id;
	private UUID changeRequestId;
	private UUID diffEntryId;
	private UUID blockId;
	private UUID authorId;
	private String body;
	private Instant createdAt;
}
