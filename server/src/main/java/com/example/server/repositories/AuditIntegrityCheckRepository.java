package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.AuditIntegrityCheck;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditIntegrityCheckRepository extends JpaRepository<AuditIntegrityCheck, UUID> {
}
