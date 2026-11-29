package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.ComplianceRule;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceRuleRepository extends JpaRepository<ComplianceRule, UUID> {
}
