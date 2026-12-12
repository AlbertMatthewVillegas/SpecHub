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
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {
	@Id
	private UUID id;
	@Column(unique = true)
	private String googleSubjectId;
	@Column(nullable = false, unique = true, length = 254)
	private String email;
	@Column(length = 60)
	private String passwordHash;
	private String displayName;
	@Column(length = 2048)
	private String avatarUrl;
	private boolean isActive;
	@Column(nullable = false)
	private Instant createdAt;
	private Instant lastLoginAt;
}
