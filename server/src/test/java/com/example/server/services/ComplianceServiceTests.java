package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.example.server.audit.AuditLog;
import com.example.server.compliance.dto.ComplianceRuleRequest;
import com.example.server.compliance.dto.DraftComplianceCheckRequest;
import com.example.server.entities.ComplianceCheckResult;
import com.example.server.entities.Commit;
import com.example.server.entities.Branch;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.ComplianceCheckRun;
import com.example.server.entities.ComplianceRule;
import com.example.server.entities.ComplianceRuleVersion;
import com.example.server.entities.DocumentBlock;
import com.example.server.entities.EntityEnums.CheckResultStatus;
import com.example.server.entities.EntityEnums.CheckTrigger;
import com.example.server.entities.EntityEnums.DocumentBlockType;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.EntityEnums.RuleSeverity;
import com.example.server.entities.EntityEnums.RuleType;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.ComplianceCheckResultRepository;
import com.example.server.repositories.ComplianceCheckRunRepository;
import com.example.server.repositories.ComplianceRuleRepository;
import com.example.server.repositories.ComplianceRuleVersionRepository;
import com.example.server.repositories.DocumentBlockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ComplianceServiceTests {
	@Mock
	private AuditLog auditLog;
	@Mock
	private ComplianceRuleRepository rules;
	@Mock
	private ComplianceRuleVersionRepository versions;
	@Mock
	private ComplianceCheckRunRepository runs;
	@Mock
	private ComplianceCheckResultRepository results;
	@Mock
	private DocumentBlockRepository blocks;
	@Mock
	private CommitRepository commits;
	@Mock
	private ChangeRequestRepository changeRequests;
	@Mock
	private BranchRepository branches;
	@Mock
	private AccessService accessService;

	private ComplianceService service;

	@BeforeEach
	void setUp() {
		service = new ComplianceService(
				rules, versions, runs, results, blocks, commits, changeRequests, branches, accessService, auditLog);
	}

	@Test
	void createComplianceRuleSavesAnImmutableFirstVersion() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		when(versions.save(any(ComplianceRuleVersion.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		when(rules.save(any(ComplianceRule.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.createComplianceRule(
				actorId,
				documentId,
				new ComplianceRuleRequest(
						"Required scope",
						"Every document has a scope heading.",
						RuleType.REQUIRED_SECTION,
						RuleSeverity.GATING,
						Map.of("heading", "Scope")));

		ArgumentCaptor<ComplianceRuleVersion> versionCaptor =
				ArgumentCaptor.forClass(ComplianceRuleVersion.class);
		verify(versions).save(versionCaptor.capture());
		ComplianceRuleVersion version = versionCaptor.getValue();
		assertEquals(response.id(), version.getRuleId());
		assertEquals(response.currentVersionId(), version.getId());
		assertEquals(1, version.getVersionNumber());
		assertEquals("Scope", version.getConfig().get("heading"));
		assertEquals(actorId, version.getChangedById());
		assertNotNull(version.getChangedAt());
		assertEquals(1, response.versionNumber());
	}

	@Test
	void complianceRuleWritesRequireAComplianceRole() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
				.when(accessService).requireComplianceManager(actorId, documentId);

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.createComplianceRule(
						actorId,
						documentId,
						new ComplianceRuleRequest(
								"Required scope", "", RuleType.REQUIRED_SECTION,
								RuleSeverity.GATING, Map.of("heading", "Scope"))));

		assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
		verify(rules, never()).save(any(ComplianceRule.class));
		verify(versions, never()).save(any(ComplianceRuleVersion.class));
	}

	@Test
	void unsupportedAiRuleTypeIsRejectedInsteadOfStoredAsAnUnimplementedRule() {
		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.createComplianceRule(
						UUID.randomUUID(),
						UUID.randomUUID(),
						new ComplianceRuleRequest(
								"AI review",
								"",
								RuleType.AI_ADVISORY,
								RuleSeverity.ADVISORY,
								Map.of())));

		assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
	}

	@Test
	void commitCheckReportsMissingRequiredTextAndFailsTheGatingRun() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID commitId = UUID.randomUUID();
		UUID ruleId = UUID.randomUUID();
		UUID versionId = UUID.randomUUID();
		UUID blockId = UUID.randomUUID();
		Commit commit = new Commit();
		commit.setId(commitId);
		commit.setDocumentId(documentId);
		DocumentBlock block = new DocumentBlock();
		block.setId(blockId);
		block.setCommitId(commitId);
		block.setType(DocumentBlockType.PARAGRAPH);
		block.setContent(Map.of("text", "The document body."));
		ComplianceRule rule = new ComplianceRule();
		rule.setId(ruleId);
		rule.setDocumentId(documentId);
		rule.setEnabled(true);
		rule.setCurrentVersionId(versionId);
		ComplianceRuleVersion version = new ComplianceRuleVersion();
		version.setId(versionId);
		version.setRuleId(ruleId);
		version.setVersionNumber(3);
		version.setName("Required phrase");
		version.setType(RuleType.MANDATORY_TEXT);
		version.setConfig(Map.of("text", "compliance statement"));
		version.setSeverity(RuleSeverity.GATING);

		when(commits.findById(commitId)).thenReturn(Optional.of(commit));
		when(blocks.findAllByCommitIdOrderByPositionAsc(commitId)).thenReturn(List.of(block));
		when(rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(List.of(rule));
		when(versions.findById(versionId)).thenReturn(Optional.of(version));
		when(runs.save(any(ComplianceCheckRun.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.runChecksOnCommit(actorId, commitId);

		verify(results).saveAll(any());
		assertEquals(CheckResultStatus.FAIL, response.results().get(0).status());
		assertEquals(blockId, response.results().get(0).blockId());
		assertEquals(Integer.valueOf(0), response.results().get(0).locationStart());
		assertFalse(response.passedGating());
		assertEquals(CheckTrigger.COMMIT, response.trigger());
		assertEquals("Required phrase", response.results().get(0).ruleName());
		assertTrue(response.results().get(0).explanation().contains("not found"));

		ArgumentCaptor<ComplianceCheckRun> runCaptor = ArgumentCaptor.forClass(ComplianceCheckRun.class);
		verify(runs, org.mockito.Mockito.times(2)).save(runCaptor.capture());
		assertNotNull(runCaptor.getAllValues().get(1).getCompletedAt());
		assertFalse(runCaptor.getAllValues().get(1).isPassedGating());
		assertTrue(runCaptor.getAllValues().get(1).getStartedAt().isBefore(Instant.now()));
	}

	@Test
	void rerunningAChangeRequestCheckUsesTheLatestHeadAndIsMarkedManual() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		UUID originalRunId = UUID.randomUUID();
		UUID changeRequestId = UUID.randomUUID();
		UUID sourceBranchId = UUID.randomUUID();
		UUID latestCommitId = UUID.randomUUID();
		ComplianceCheckRun originalRun = new ComplianceCheckRun();
		originalRun.setId(originalRunId);
		originalRun.setDocumentId(documentId);
		originalRun.setCommitId(UUID.randomUUID());
		originalRun.setChangeRequestId(changeRequestId);
		ChangeRequest changeRequest = new ChangeRequest();
		changeRequest.setId(changeRequestId);
		changeRequest.setDocumentId(documentId);
		changeRequest.setSourceBranchId(sourceBranchId);
		Branch source = new Branch();
		source.setId(sourceBranchId);
		source.setDocumentId(documentId);
		source.setHeadCommitId(latestCommitId);
		Commit latestCommit = new Commit();
		latestCommit.setId(latestCommitId);
		latestCommit.setDocumentId(documentId);
		when(runs.findByIdAndDocumentId(originalRunId, documentId)).thenReturn(Optional.of(originalRun));
		when(changeRequests.findById(changeRequestId)).thenReturn(Optional.of(changeRequest));
		when(branches.findById(sourceBranchId)).thenReturn(Optional.of(source));
		when(commits.findById(latestCommitId)).thenReturn(Optional.of(latestCommit));
		when(blocks.findAllByCommitIdOrderByPositionAsc(latestCommitId)).thenReturn(List.of());
		when(rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(List.of());
		when(runs.save(any(ComplianceCheckRun.class))).thenAnswer(invocation -> invocation.getArgument(0));

		var response = service.rerunChecks(actorId, documentId, originalRunId);

		assertEquals(CheckTrigger.MANUAL, response.trigger());
		assertEquals(changeRequestId, response.changeRequestId());
		assertEquals(latestCommitId, response.commitId());
		assertTrue(response.passedGating());
	}

	@Test
	void ruleFromAnotherDocumentCannotBeUpdatedThroughTheSelectedDocument() {
		UUID actorId = UUID.randomUUID();
		UUID selectedDocumentId = UUID.randomUUID();
		UUID foreignRuleId = UUID.randomUUID();
		when(rules.findByIdAndDocumentId(foreignRuleId, selectedDocumentId)).thenReturn(Optional.empty());

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.updateComplianceRule(
						actorId,
						selectedDocumentId,
						foreignRuleId,
						new ComplianceRuleRequest(
								"Required scope", "", RuleType.REQUIRED_SECTION,
								RuleSeverity.GATING, Map.of("heading", "Scope"))));

		assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
		verify(accessService).requireComplianceManager(actorId, selectedDocumentId);
		verify(rules, never()).save(any(ComplianceRule.class));
		verify(versions, never()).save(any(ComplianceRuleVersion.class));
	}

	@Test
	void ruleFromAnotherDocumentCannotBeToggledOrInspectedThroughTheSelectedDocument() {
		UUID actorId = UUID.randomUUID();
		UUID selectedDocumentId = UUID.randomUUID();
		UUID foreignRuleId = UUID.randomUUID();
		when(rules.findByIdAndDocumentId(foreignRuleId, selectedDocumentId)).thenReturn(Optional.empty());

		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
				() -> service.setRuleEnabled(actorId, selectedDocumentId, foreignRuleId,
						new com.example.server.compliance.dto.SetComplianceRuleEnabledRequest(false)))
				.getStatusCode());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
				() -> service.getRuleVersionHistory(actorId, selectedDocumentId, foreignRuleId))
				.getStatusCode());
		assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class,
				() -> service.getRule(actorId, selectedDocumentId, foreignRuleId))
				.getStatusCode());
		verify(versions, never()).findAllByRuleIdOrderByVersionNumberDesc(any());
	}

	@Test
	void checkRunFromAnotherDocumentCannotBeRerunThroughTheSelectedDocument() {
		UUID actorId = UUID.randomUUID();
		UUID selectedDocumentId = UUID.randomUUID();
		UUID foreignRunId = UUID.randomUUID();
		when(runs.findByIdAndDocumentId(foreignRunId, selectedDocumentId)).thenReturn(Optional.empty());

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.rerunChecks(actorId, selectedDocumentId, foreignRunId));

		assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
		verify(accessService).requireDocumentPermission(actorId, selectedDocumentId, Permission.COMMENT);
		verify(runs, never()).save(any(ComplianceCheckRun.class));
	}

	@Test
	void draftCheckEvaluatesEnabledRulesWithoutPersistingARun() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();
		ComplianceRule scope = draftRule(documentId, RuleType.REQUIRED_SECTION, RuleSeverity.ADVISORY,
				Map.of("heading", "Scope"), true);
		ComplianceRule banned = draftRule(documentId, RuleType.BANNED_TEXT, RuleSeverity.GATING,
				Map.of("text", "guarantee"), true);
		ComplianceRule disabled = draftRule(documentId, RuleType.MANDATORY_TEXT, RuleSeverity.GATING,
				Map.of("text", "never present"), false);
		when(rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId))
				.thenReturn(List.of(scope, banned, disabled));

		var response = service.checkDraft(actorId, documentId, new DraftComplianceCheckRequest(List.of(
				new DraftComplianceCheckRequest.Block(DocumentBlockType.HEADING, "1. Scope", null),
				new DraftComplianceCheckRequest.Block(DocumentBlockType.PARAGRAPH, "We guarantee uptime.", null))));

		verify(accessService).requireDocumentAccess(actorId, documentId);
		assertEquals(2, response.results().size());
		assertFalse(response.passedGating());
		assertEquals(2, response.blockCount());

		var scopeResult = response.results().get(0);
		assertEquals(scope.getId(), scopeResult.ruleId());
		assertEquals(CheckResultStatus.PASS, scopeResult.status());
		assertEquals(0, scopeResult.blockIndex());

		var bannedResult = response.results().get(1);
		assertEquals(CheckResultStatus.FAIL, bannedResult.status());
		assertEquals(RuleSeverity.GATING, bannedResult.severity());
		assertEquals(1, bannedResult.blockIndex());
		assertEquals(3, bannedResult.locationStart());
		assertEquals(12, bannedResult.locationEnd());

		verify(runs, never()).save(any(ComplianceCheckRun.class));
		verify(results, never()).saveAll(org.mockito.ArgumentMatchers.<List<ComplianceCheckResult>>any());
	}

	@Test
	void draftCheckKeepsClauseNumbersOnlyForClauses() {
		UUID documentId = UUID.randomUUID();
		ComplianceRule numbering = draftRule(documentId, RuleType.FORMATTING, RuleSeverity.GATING,
				Map.of("format", "CLAUSE_NUMBERING"), true);
		when(rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId)).thenReturn(List.of(numbering));

		var passing = service.checkDraft(UUID.randomUUID(), documentId, new DraftComplianceCheckRequest(List.of(
				new DraftComplianceCheckRequest.Block(DocumentBlockType.PARAGRAPH, "Intro", "9"),
				new DraftComplianceCheckRequest.Block(DocumentBlockType.CLAUSE, "Clause text", "1.1"))));
		assertTrue(passing.passedGating());

		var failing = service.checkDraft(UUID.randomUUID(), documentId, new DraftComplianceCheckRequest(List.of(
				new DraftComplianceCheckRequest.Block(DocumentBlockType.CLAUSE, "Unnumbered", "  "))));
		assertFalse(failing.passedGating());
		assertEquals(0, failing.results().get(0).blockIndex());
	}

	@Test
	void draftCheckRejectsBlocksWithoutATypeAndRequiresDocumentAccess() {
		UUID actorId = UUID.randomUUID();
		UUID documentId = UUID.randomUUID();

		ResponseStatusException invalid = assertThrows(ResponseStatusException.class,
				() -> service.checkDraft(actorId, documentId, new DraftComplianceCheckRequest(List.of(
						new DraftComplianceCheckRequest.Block(null, "text", null)))));
		assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());

		UUID outsider = UUID.randomUUID();
		doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
				.when(accessService).requireDocumentAccess(outsider, documentId);
		ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
				() -> service.checkDraft(outsider, documentId, new DraftComplianceCheckRequest(List.of())));
		assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());
		verify(rules, never()).findAllByDocumentIdOrderByCreatedAtDesc(documentId);
	}

	private ComplianceRule draftRule(
			UUID documentId,
			RuleType type,
			RuleSeverity severity,
			Map<String, Object> config,
			boolean enabled) {
		ComplianceRule rule = new ComplianceRule();
		rule.setId(UUID.randomUUID());
		rule.setDocumentId(documentId);
		rule.setName(type.name());
		rule.setType(type);
		rule.setSeverity(severity);
		rule.setEnabled(enabled);
		rule.setCurrentVersionId(UUID.randomUUID());
		rule.setCreatedAt(Instant.now());
		if (enabled) {
			ComplianceRuleVersion version = new ComplianceRuleVersion();
			version.setId(rule.getCurrentVersionId());
			version.setRuleId(rule.getId());
			version.setVersionNumber(1);
			version.setName(type.name());
			version.setType(type);
			version.setSeverity(severity);
			version.setConfig(config);
			version.setEnabled(true);
			when(versions.findById(version.getId())).thenReturn(Optional.of(version));
		}
		return rule;
	}
}
