package com.example.server.entities;

import java.time.Instant;
import java.util.List;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import static com.example.server.entities.EntityEnums.Role;

@Entity
@Table(name = "branch_protections")
@Getter
@Setter
@NoArgsConstructor
public class BranchProtection {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID branchId;
	private int requiredApprovals;
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.JSON)
	private List<Role> requiredApproverRoles;
	/**
	 * Groups whose members may approve and merge (FR-8.6), as well as having a role that allows it. Null means any
	 * group; empty means none, which is left when the chosen groups are deleted, so deleting never widens access.
	 */
	@JdbcTypeCode(SqlTypes.JSON)
	private List<UUID> allowedApproverGroupIds;
	@JdbcTypeCode(SqlTypes.JSON)
	private List<UUID> allowedMergerGroupIds;
	private boolean requireGatingChecksPass;
	private boolean invalidateApprovalsOnNewCommit;
	private UUID updatedById;
	private Instant updatedAt;
}
