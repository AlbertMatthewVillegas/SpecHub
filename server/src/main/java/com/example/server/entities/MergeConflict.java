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
	private UUID changeRequestId;
	private UUID blockId;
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
