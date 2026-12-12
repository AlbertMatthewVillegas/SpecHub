package com.example.server.entities;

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

import static com.example.server.entities.EntityEnums.DocumentBlockType;

@Entity
@Table(name = "document_blocks")
@Getter
@Setter
@NoArgsConstructor
public class DocumentBlock {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID commitId;
	private UUID parentBlockId;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private DocumentBlockType type;
	private int position;
	@Column(length = 50)
	private String clauseNumber;
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false)
	private Object content;
	private String contentHash;
}
