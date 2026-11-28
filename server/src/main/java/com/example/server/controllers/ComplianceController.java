package com.example.server.controllers;

import com.example.server.services.ComplianceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/compliance")
public class ComplianceController {
	private final ComplianceService complianceService;

	public ComplianceController(ComplianceService complianceService) {
		this.complianceService = complianceService;
	}

	@PostMapping("/rules")
	public void createComplianceRule() {
		complianceService.createComplianceRule();
	}

	@PutMapping("/rules")
	public void updateComplianceRule() {
		complianceService.updateComplianceRule();
	}

	@PutMapping("/rules/enabled")
	public void setRuleEnabled() {
		complianceService.setRuleEnabled();
	}

	@PostMapping("/rules/evaluate")
	public void evaluateRule() {
		complianceService.evaluateRule();
	}

	@PutMapping("/rules/severity")
	public void setRuleSeverity() {
		complianceService.setRuleSeverity();
	}

	@PostMapping("/checks/commit")
	public void runChecksOnCommit() {
		complianceService.runChecksOnCommit();
	}

	@PostMapping("/checks/change-request")
	public void runChecksOnChangeRequest() {
		complianceService.runChecksOnChangeRequest();
	}

	@GetMapping("/checks/results")
	public void getCheckResults() {
		complianceService.getCheckResults();
	}

	@GetMapping("/rules/history")
	public void getRuleVersionHistory() {
		complianceService.getRuleVersionHistory();
	}

	@GetMapping("/rules/in-force")
	public void getRulesInForceAt() {
		complianceService.getRulesInForceAt();
	}

	@PostMapping("/checks/rerun")
	public void rerunChecks() {
		complianceService.rerunChecks();
	}
}
