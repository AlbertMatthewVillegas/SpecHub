package com.example.server.repositories;

import java.time.Instant;
import java.util.UUID;
import java.util.Optional;

import com.example.server.entities.ComplianceCheckRun;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceCheckRunRepository extends JpaRepository<ComplianceCheckRun, UUID> {
	Page<ComplianceCheckRun> findAllByDocumentId(UUID documentId, Pageable pageable);

	Optional<ComplianceCheckRun> findByIdAndDocumentId(UUID id, UUID documentId);

	Optional<ComplianceCheckRun> findFirstByChangeRequestIdOrderByStartedAtDesc(UUID changeRequestId);

	Optional<ComplianceCheckRun> findFirstByCommitIdOrderByStartedAtDesc(UUID commitId);

	Optional<ComplianceCheckRun> findFirstByCommitIdAndStartedAtLessThanEqualOrderByStartedAtDesc(
			UUID commitId, Instant startedAt);
}
