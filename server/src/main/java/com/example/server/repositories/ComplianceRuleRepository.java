package com.example.server.repositories;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

import com.example.server.entities.ComplianceRule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceRuleRepository extends JpaRepository<ComplianceRule, UUID> {
	List<ComplianceRule> findAllByDocumentIdOrderByCreatedAtDesc(UUID documentId);

	Optional<ComplianceRule> findByIdAndDocumentId(UUID id, UUID documentId);
}
