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
@Table(name = "tags")
@Getter
@Setter
@NoArgsConstructor
public class Tag {
	@Id
	private UUID id;
	private UUID documentId;
	private UUID commitId;
	private String name;
	private UUID createdById;
	private Instant createdAt;
}
