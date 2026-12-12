package com.example.server.repositories;

import java.util.UUID;
import java.util.Collection;
import java.util.List;

import com.example.server.entities.ComplianceCheckResult;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceCheckResultRepository extends JpaRepository<ComplianceCheckResult, UUID> {
	List<ComplianceCheckResult> findAllByRunIdOrderByIdAsc(UUID runId);

	List<ComplianceCheckResult> findAllByRunIdInOrderByIdAsc(Collection<UUID> runIds);
}
