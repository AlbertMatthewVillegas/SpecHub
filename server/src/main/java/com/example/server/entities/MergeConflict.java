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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import static com.example.server.entities.EntityEnums.ConflictResolutionChoice;

@Entity
@Table(name = "merge_conflicts")
@Getter
@Setter
@NoArgsConstructor
public class MergeConflict {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID changeRequestId;
	private UUID blockId;
	/** The merge this conflict belongs to: it is only valid while the branches are at these commits. */
	private UUID baseCommitId;
	private UUID sourceCommitId;
	private UUID targetCommitId;
	/** Order among the merge's conflicts, from 0. */
	private int conflictIndex;
	/** Identifies the conflicting content, so a resolution carries over when the same conflict is detected again. */
	private String signature;
	@JdbcTypeCode(SqlTypes.JSON)
	private Object baseContent;
	@JdbcTypeCode(SqlTypes.JSON)
	private Object sourceContent;
	@JdbcTypeCode(SqlTypes.JSON)
	private Object targetContent;
	@Enumerated(EnumType.STRING)
	private ConflictResolutionChoice resolution;
	@JdbcTypeCode(SqlTypes.JSON)
	private Object resolvedContent;
	private UUID resolvedById;
	private Instant resolvedAt;
}
