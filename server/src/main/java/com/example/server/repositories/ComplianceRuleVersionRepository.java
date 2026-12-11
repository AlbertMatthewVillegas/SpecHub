package com.example.server.repositories;

import java.util.UUID;
import java.time.Instant;
import java.util.List;

import com.example.server.entities.ComplianceRuleVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceRuleVersionRepository extends JpaRepository<ComplianceRuleVersion, UUID> {
	List<ComplianceRuleVersion> findAllByRuleIdOrderByVersionNumberDesc(UUID ruleId);

	List<ComplianceRuleVersion> findAllByRuleIdInOrderByVersionNumberDesc(java.util.Collection<UUID> ruleIds);

	List<ComplianceRuleVersion> findAllByRuleIdAndChangedAtLessThanEqualOrderByVersionNumberDesc(
			UUID ruleId,
			Instant changedAt);
}
