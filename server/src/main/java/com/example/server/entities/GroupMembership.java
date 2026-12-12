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
@Table(name = "group_memberships")
@Getter
@Setter
@NoArgsConstructor
public class GroupMembership {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID groupId;
	@Column(nullable = false)
	private UUID userId;
	private UUID addedById;
	@Column(nullable = false)
	private Instant addedAt;
}
