package com.example.server.entities;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import static com.example.server.entities.EntityEnums.Role;

@Entity
@Table(name = "document_role_assignments")
@Getter
@Setter
@NoArgsConstructor
public class DocumentRoleAssignment {
	@Id
	private UUID id;
	private UUID documentId;
	@Enumerated(EnumType.STRING)
	private Role role;
	private UUID userId;
	private UUID groupId;
	private UUID grantedById;
	private Instant grantedAt;
}
