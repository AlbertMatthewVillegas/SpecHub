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

import static com.example.server.entities.EntityEnums.FileFormat;
import static com.example.server.entities.EntityEnums.ImportExportDirection;

@Entity
@Table(name = "import_export_records")
@Getter
@Setter
@NoArgsConstructor
public class ImportExportRecord {
	@Id
	private UUID id;
	@Column(nullable = false)
	private UUID documentId;
	private UUID commitId;
	@Column(nullable = false)
	private UUID userId;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ImportExportDirection direction;
	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private FileFormat format;
	@Column(length = 255)
	private String fileName;
	private Boolean isApprovedVersion;
	@Column(nullable = false)
	private Instant createdAt;
}
