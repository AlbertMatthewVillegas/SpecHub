package com.example.server.repositories;

import java.util.UUID;

import com.example.server.entities.ComplianceReport;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ComplianceReportRepository extends JpaRepository<ComplianceReport, UUID> {
}
