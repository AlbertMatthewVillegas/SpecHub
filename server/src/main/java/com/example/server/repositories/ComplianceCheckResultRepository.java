package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.ComplianceCheckResult;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceCheckResultRepository extends JpaRepository<ComplianceCheckResult, UUID> {
}
