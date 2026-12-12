package com.example.server.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.entities.AuditEntry;
import com.example.server.entities.Commit;
import com.example.server.entities.ComplianceCheckResult;
import com.example.server.entities.ComplianceCheckRun;
import com.example.server.entities.ComplianceReport;
import com.example.server.entities.ComplianceRuleVersion;
import com.example.server.entities.Document;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.EntityEnums.CheckResultStatus;
import com.example.server.entities.EntityEnums.ComplianceReportFormat;
import com.example.server.entities.EntityEnums.Permission;
import com.example.server.entities.EntityEnums.RuleSeverity;
import com.example.server.entities.User;
import com.example.server.repositories.ApprovalRepository;
import com.example.server.repositories.AuditEntryRepository;
import com.example.server.repositories.AuditIntegrityCheckRepository;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.ComplianceCheckResultRepository;
import com.example.server.repositories.ComplianceCheckRunRepository;
import com.example.server.repositories.ComplianceReportRepository;
import com.example.server.repositories.ComplianceRuleVersionRepository;
import com.example.server.repositories.DocumentRepository;
import com.example.server.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuditServiceTests {
	@Mock
	private AuditLog auditLog;
	@Mock
	private AuditEntryRepository entries;
	@Mock
	private AuditIntegrityCheckRepository integrityChecks;
	@Mock
	private ComplianceReportRepository reports;
	@Mock
	private DocumentRepository documents;
	@Mock
	private CommitRepository commits;
	@Mock
	private BranchRepository branches;
	@Mock
	private ChangeRequestRepository changeRequests;
	@Mock
	private ApprovalRepository approvals;
	@Mock
	private ComplianceCheckRunRepository runs;
	@Mock
	private ComplianceCheckResultRepository results;
	@Mock
	private ComplianceRuleVersionRepository ruleVersions;
	@Mock
	private UserRepository users;
	@Mock
	private AccessService accessService;
	@Mock
	private VersionControlService versionControl;
	@InjectMocks
	private AuditService service;

	private final UUID auditorId = UUID.randomUUID();
	private final Document document = new Document();
	private final Commit commit = new Commit();
	private final User approver = new User();
	private final Instant approvedAt = Instant.parse("2026-03-01T10:00:00Z");

	@BeforeEach
	void setUp() {
		document.setId(UUID.randomUUID());
		document.setTitle("Supplier spec");
		commit.setId(UUID.randomUUID());
		commit.setDocumentId(document.getId());
		commit.setRationale("=Tighten tolerances");
		commit.setCreatedAt(Instant.parse("2026-02-01T10:00:00Z"));
		approver.setId(UUID.randomUUID());
		approver.setDisplayName("Ana");
		lenient().when(documents.findById(document.getId())).thenReturn(Optional.of(document));
		lenient().when(commits.findById(commit.getId())).thenReturn(Optional.of(commit));
		lenient().when(users.findById(approver.getId())).thenReturn(Optional.of(approver));
		lenient().when(versionControl.historyOf(document.getId(), commit.getId())).thenReturn(List.of(commit));
	}

	@Test
	void everythingNeedsTheExportReportsPermission() {
		doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(accessService)
				.requireDocumentPermission(auditorId, document.getId(), Permission.EXPORT_REPORTS);
		AuditLog.Filter all = new AuditLog.Filter(null, null, null, null, null);

		assertThrows(ResponseStatusException.class, () -> service.getAuditorView(auditorId, document.getId()));
		assertThrows(ResponseStatusException.class, () -> service.getAuditLog(auditorId, document.getId(), all, null));
		assertThrows(ResponseStatusException.class, () -> service.verifyAuditTrailIntegrity(auditorId, document.getId()));
		assertThrows(ResponseStatusException.class,
				() -> service.generateComplianceReport(auditorId, document.getId(), commit.getId()));
		assertThrows(ResponseStatusException.class,
				() -> service.exportReport(auditorId, document.getId(), commit.getId(), ComplianceReportFormat.PDF));
		assertThrows(ResponseStatusException.class,
				() -> service.exportAuditLog(auditorId, document.getId(), all, ComplianceReportFormat.CSV));
		verifyNoInteractions(auditLog, reports);
	}

	@Test
	void reportUsesTheCheckResultsFromTheTimeOfApproval() {
		document.setApprovedCommitId(commit.getId());
		document.setApprovedById(approver.getId());
		document.setApprovedAt(approvedAt);
		ComplianceCheckRun run = new ComplianceCheckRun();
		run.setId(UUID.randomUUID());
		run.setPassedGating(true);
		ComplianceRuleVersion rule = new ComplianceRuleVersion();
		rule.setId(UUID.randomUUID());
		rule.setName("Scope section");
		rule.setVersionNumber(2);
		ComplianceCheckResult result = new ComplianceCheckResult();
		result.setRuleVersionId(rule.getId());
		result.setSeverity(RuleSeverity.GATING);
		result.setStatus(CheckResultStatus.PASS);
		when(runs.findFirstByCommitIdAndStartedAtLessThanEqualOrderByStartedAtDesc(commit.getId(), approvedAt))
				.thenReturn(Optional.of(run));
		when(results.findAllByRunIdOrderByIdAsc(run.getId())).thenReturn(List.of(result));
		when(ruleVersions.findAllById(List.of(rule.getId()))).thenReturn(List.of(rule));

		var report = service.generateComplianceReport(auditorId, document.getId(), commit.getId());

		assertEquals("Ana", report.approval().approverName());
		assertEquals(approvedAt, report.approval().approvedAt());
		assertTrue(report.approval().isCurrent());
		assertEquals("Scope section", report.checks().results().get(0).ruleName());
		assertEquals(2, report.checks().results().get(0).ruleVersion());
		assertEquals("=Tighten tolerances", report.history().get(0).rationale());
	}

	@Test
	void reportFindsTheApprovalOfAReplacedVersionInTheAuditTrail() {
		document.setApprovedCommitId(UUID.randomUUID());
		when(entries.findAllByDocumentIdAndCommitIdAndActionAndResultOrderBySequenceDesc(
				document.getId(), commit.getId(), AuditAction.SET_APPROVED_VERSION, AuditEvent.SUCCESS))
				.thenReturn(List.of(new AuditEntry(UUID.randomUUID(), 4, approver.getId(), AuditAction.SET_APPROVED_VERSION,
						document.getId(), commit.getId(), null, null, AuditEvent.SUCCESS, Map.of(), approvedAt, null, "hash")));

		var report = service.generateComplianceReport(auditorId, document.getId(), commit.getId());

		assertEquals("Ana", report.approval().approverName());
		assertFalse(report.approval().isCurrent());
	}

	@Test
	void reportOfAnUnapprovedVersionSaysSo() {
		var report = service.generateComplianceReport(auditorId, document.getId(), commit.getId());

		assertNull(report.approval());
		assertNull(report.checks());
	}

	@Test
	void exportingAReportIsRecordedAndDisarmsFormulas() {
		var file = service.exportReport(auditorId, document.getId(), commit.getId(), ComplianceReportFormat.CSV);

		String csv = new String(Base64.getDecoder().decode(file.content()), StandardCharsets.UTF_8);
		assertTrue(csv.contains("'=Tighten tolerances"));
		assertTrue(file.fileName().endsWith(".csv"));
		verify(reports).save(any(ComplianceReport.class));
		ArgumentCaptor<AuditEvent> event = ArgumentCaptor.forClass(AuditEvent.class);
		verify(auditLog).record(event.capture());
		assertEquals(AuditAction.EXPORT, event.getValue().action());
		assertEquals(commit.getId(), event.getValue().commitId());
	}
}
