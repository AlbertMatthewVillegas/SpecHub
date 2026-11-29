package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, UUID> {
}
