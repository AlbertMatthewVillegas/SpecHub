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
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {
	@Id
	private UUID id;
	private String googleSubjectId;
	private String email;
	private String displayName;
	private String avatarUrl;
	private boolean isActive;
	private Instant createdAt;
	private Instant lastLoginAt;
}
