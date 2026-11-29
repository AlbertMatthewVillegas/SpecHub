package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.ImportExportRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImportExportRecordRepository extends JpaRepository<ImportExportRecord, UUID> {
}
