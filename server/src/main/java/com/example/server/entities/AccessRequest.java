package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import static com.example.server.entities.EntityEnums.AccessRequestStatus;
import static com.example.server.entities.EntityEnums.Role;

@Entity
@Table(name = "access_requests")
@Getter
@Setter
@NoArgsConstructor
public class AccessRequest {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	@Column(nullable = false)
	private UUID requesterId;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Role requestedRole;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private AccessRequestStatus status;
	private UUID decidedById;
	private Instant decidedAt;
	@Column(nullable = false)
	private Instant createdAt;
}
