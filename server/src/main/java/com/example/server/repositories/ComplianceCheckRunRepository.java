package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.ComplianceCheckRun;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceCheckRunRepository extends JpaRepository<ComplianceCheckRun, UUID> {
}
