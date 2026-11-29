package com.example.server.entities;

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

import static com.example.server.entities.EntityEnums.DiffChangeType;

@Entity
@Table(name = "diff_entries")
@Getter
@Setter
@NoArgsConstructor
public class DiffEntry {
	@Id
	private UUID id;
	private UUID fromCommitId;
	private UUID toCommitId;
	private UUID blockId;
	@Enumerated(EnumType.STRING)
	private DiffChangeType changeType;
	@JdbcTypeCode(SqlTypes.JSON)
	private Object before;
	@JdbcTypeCode(SqlTypes.JSON)
	private Object after;
	private UUID attributedCommitId;
}
