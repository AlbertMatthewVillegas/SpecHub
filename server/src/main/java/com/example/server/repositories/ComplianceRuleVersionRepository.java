package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.ComplianceRuleVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceRuleVersionRepository extends JpaRepository<ComplianceRuleVersion, UUID> {
}
