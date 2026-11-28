package com.example.server.controllers;

import com.example.server.services.AuditService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
public class AuditController {
	private final AuditService auditService;

	public AuditController(AuditService auditService) {
		this.auditService = auditService;
	}

	@PostMapping("/entries")
	public void logAuditEntry() {
		auditService.logAuditEntry();
	}

	@PostMapping("/entries/assert-immutable")
	public void assertAuditEntryImmutable() {
		auditService.assertAuditEntryImmutable();
	}

	@PostMapping("/entries/hash")
	public void computeEntryHash() {
		auditService.computeEntryHash();
	}

	@GetMapping("/entries/latest")
	public void getLatestAuditEntry() {
		auditService.getLatestAuditEntry();
	}

	@GetMapping("/integrity")
	public void verifyAuditTrailIntegrity() {
		auditService.verifyAuditTrailIntegrity();
	}

	@PostMapping("/reports")
	public void generateComplianceReport() {
		auditService.generateComplianceReport();
	}

	@PostMapping("/reports/export")
	public void exportReport() {
		auditService.exportReport();
	}

	@PostMapping("/entries/export")
	public void exportAuditLog() {
		auditService.exportAuditLog();
	}

	@GetMapping("/auditor-view")
	public void getAuditorView() {
		auditService.getAuditorView();
	}
}
