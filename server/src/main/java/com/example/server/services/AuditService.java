package com.example.server.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.audit.ReportFile;
import com.example.server.audit.dto.AuditEntryResponse;
import com.example.server.audit.dto.AuditLogPageResponse;
import com.example.server.audit.dto.AuditorViewResponse;
import com.example.server.audit.dto.ComplianceReportResponse;
import com.example.server.audit.dto.ExportedFileResponse;
import com.example.server.audit.dto.IntegrityCheckResponse;
import com.example.server.entities.AuditEntry;
import com.example.server.entities.AuditIntegrityCheck;
import com.example.server.entities.Branch;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.Commit;
import com.example.server.entities.ComplianceCheckResult;
import com.example.server.entities.ComplianceCheckRun;
import com.example.server.entities.ComplianceReport;
import com.example.server.entities.ComplianceRuleVersion;
import com.example.server.entities.Document;
import com.example.server.entities.EntityEnums.AuditAction;
import com.example.server.entities.EntityEnums.ChangeRequestStatus;
import com.example.server.entities.EntityEnums.ComplianceReportFormat;
import com.example.server.entities.EntityEnums.Permission;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Reading, checking and exporting the audit trail, and compliance reports (Feature 7). Everything here needs the
 * EXPORT_REPORTS permission on the document, which auditors have. {@link AuditLog} writes the trail.
 */
@Service
public class AuditService {
	static final int DEFAULT_PAGE_SIZE = 50;
	static final int MAX_PAGE_SIZE = 200;

	private final AuditLog auditLog;
	private final AuditEntryRepository entries;
	private final AuditIntegrityCheckRepository integrityChecks;
	private final ComplianceReportRepository reports;
	private final DocumentRepository documents;
	private final CommitRepository commits;
	private final BranchRepository branches;
	private final ChangeRequestRepository changeRequests;
	private final ApprovalRepository approvals;
	private final ComplianceCheckRunRepository runs;
	private final ComplianceCheckResultRepository results;
	private final ComplianceRuleVersionRepository ruleVersions;
	private final UserRepository users;
	private final AccessService accessService;
	private final VersionControlService versionControl;

	public AuditService(
			AuditLog auditLog,
			AuditEntryRepository entries,
			AuditIntegrityCheckRepository integrityChecks,
			ComplianceReportRepository reports,
			DocumentRepository documents,
			CommitRepository commits,
			BranchRepository branches,
			ChangeRequestRepository changeRequests,
			ApprovalRepository approvals,
			ComplianceCheckRunRepository runs,
			ComplianceCheckResultRepository results,
			ComplianceRuleVersionRepository ruleVersions,
			UserRepository users,
			AccessService accessService,
			VersionControlService versionControl) {
		this.auditLog = auditLog;
		this.entries = entries;
		this.integrityChecks = integrityChecks;
		this.reports = reports;
		this.documents = documents;
		this.commits = commits;
		this.branches = branches;
		this.changeRequests = changeRequests;
		this.approvals = approvals;
		this.runs = runs;
		this.results = results;
		this.ruleVersions = ruleVersions;
		this.users = users;
		this.accessService = accessService;
		this.versionControl = versionControl;
	}

	/** FR-7.7 (Should): What an auditor can look into on a document: who is in its audit log, and its versions. */
	@Transactional(readOnly = true)
	public AuditorViewResponse getAuditorView(UUID actorId, UUID documentId) {
		Document document = findReportableDocument(actorId, documentId);
		List<Commit> versions = commits.findAllByDocumentId(documentId).stream()
				.sorted(Comparator.comparing(Commit::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
				.toList();
		List<UUID> actorIds = entries.findActorIds(documentId);
		List<UUID> people = new ArrayList<>(actorIds);
		versions.forEach(version -> people.add(version.getAuthorId()));
		Map<UUID, User> usersById = usersById(people);
		Map<UUID, String> branchNames = branchNames(documentId);
		return new AuditorViewResponse(
				documentId,
				document.getTitle(),
				entries.countByDocumentId(documentId),
				actorIds.stream()
						.map(id -> new AuditorViewResponse.Actor(id, nameOf(usersById.get(id))))
						.sorted(Comparator.comparing(AuditorViewResponse.Actor::name, String.CASE_INSENSITIVE_ORDER))
						.toList(),
				versions.stream()
						.map(version -> new AuditorViewResponse.Version(
								version.getId(),
								branchNames.get(version.getBranchId()),
								version.getRationale(),
								nameOf(usersById.get(version.getAuthorId())),
								version.getCreatedAt(),
								version.getId().equals(document.getApprovedCommitId())))
						.toList());
	}

	/** FR-7.1, FR-7.7: A page of a document's audit log, newest first. */
	@Transactional(readOnly = true)
	public AuditLogPageResponse getAuditLog(UUID actorId, UUID documentId, AuditLog.Filter filter, Integer limit) {
		findReportableDocument(actorId, documentId);
		int pageSize = limit == null ? DEFAULT_PAGE_SIZE : limit;
		if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
			throw badRequest("The page size must be between 1 and " + MAX_PAGE_SIZE);
		}
		requireDateRange(filter);
		List<AuditEntry> found = auditLog.find(documentId, filter, pageSize + 1);
		List<AuditEntry> page = found.subList(0, Math.min(pageSize, found.size()));
		return new AuditLogPageResponse(toResponses(page),
				found.size() > pageSize ? page.get(page.size() - 1).getSequence() : null);
	}

	/**
	 * FR-7.4 (Should): Check the audit trail and report every broken link. There is one chain for all documents, so all
	 * of it is checked; only the positions of broken links are shown, not other documents' entries.
	 */
	@Transactional
	public IntegrityCheckResponse verifyAuditTrailIntegrity(UUID actorId, UUID documentId) {
		findReportableDocument(actorId, documentId);
		AuditLog.Verification verification = auditLog.verify();
		AuditIntegrityCheck check = new AuditIntegrityCheck();
		check.setId(UUID.randomUUID());
		check.setRunById(actorId);
		check.setFromSequence(verification.fromSequence());
		check.setToSequence(verification.toSequence());
		check.setValid(verification.problems().isEmpty());
		check.setFirstBrokenSequence(verification.problems().isEmpty() ? null : verification.problems().get(0).sequence());
		check.setRanAt(Instant.now());
		integrityChecks.save(check);
		return new IntegrityCheckResponse(
				check.isValid(),
				verification.entryCount(),
				check.getFromSequence(),
				check.getToSequence(),
				verification.problems().stream()
						.map(problem -> new IntegrityCheckResponse.BrokenLink(problem.sequence(), problem.description()))
						.toList(),
				check.getRanAt());
	}

	/**
	 * FR-7.5 (Must): The approver, approval time, change history with rationales, and compliance check results of any
	 * version. The results are those at the time of approval.
	 */
	@Transactional(readOnly = true)
	public ComplianceReportResponse generateComplianceReport(UUID actorId, UUID documentId, UUID commitId) {
		Document document = findReportableDocument(actorId, documentId);
		if (commitId == null) {
			throw badRequest("Choose the version to report on");
		}
		Commit version = commits.findById(commitId)
				.filter(commit -> documentId.equals(commit.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Version not found"));
		List<Commit> history = versionControl.historyOf(documentId, commitId);
		Map<UUID, User> authors = usersById(history.stream().map(Commit::getAuthorId).toList());
		Map<UUID, String> branchNames = branchNames(documentId);
		Function<Commit, ComplianceReportResponse.Version> toVersion = commit -> new ComplianceReportResponse.Version(
				commit.getId(),
				branchNames.get(commit.getBranchId()),
				nameOf(authors.get(commit.getAuthorId())),
				commit.getCreatedAt(),
				commit.getRationale(),
				commit.isRestore());
		ComplianceReportResponse.Approval approval = approvalOf(document, commitId);
		return new ComplianceReportResponse(
				documentId,
				document.getTitle(),
				toVersion.apply(version),
				approval,
				reviewsOf(documentId, commitId),
				history.stream().map(toVersion).toList(),
				checksOf(commitId, approval == null ? null : approval.approvedAt()),
				Instant.now());
	}

	/** The document remembers only its current approval, so that of a replaced version comes from the audit trail. */
	private ComplianceReportResponse.Approval approvalOf(Document document, UUID commitId) {
		if (commitId.equals(document.getApprovedCommitId())) {
			return approval(document.getApprovedById(), document.getApprovedAt(), true);
		}
		return entries.findAllByDocumentIdAndCommitIdAndActionAndResultOrderBySequenceDesc(
						document.getId(), commitId, AuditAction.SET_APPROVED_VERSION, AuditEvent.SUCCESS).stream()
				.findFirst()
				.map(entry -> approval(entry.getActorId(), entry.getOccurredAt(), false))
				.orElse(null);
	}

	private ComplianceReportResponse.Approval approval(UUID approverId, Instant approvedAt, boolean isCurrent) {
		String name = approverId == null ? "Unknown user" : nameOf(users.findById(approverId).orElse(null));
		return new ComplianceReportResponse.Approval(approverId, name, approvedAt, isCurrent);
	}

	private List<ComplianceReportResponse.Review> reviewsOf(UUID documentId, UUID commitId) {
		List<ComplianceReportResponse.Review> reviews = new ArrayList<>();
		for (ChangeRequest changeRequest : changeRequests.findAllByDocumentIdAndMergedCommitId(documentId, commitId)) {
			if (changeRequest.getStatus() != ChangeRequestStatus.MERGED) {
				continue;
			}
			var decisions = approvals.findAllByChangeRequestIdOrderByCreatedAtDesc(changeRequest.getId());
			Map<UUID, User> reviewers = usersById(decisions.stream().map(decision -> decision.getApproverId()).toList());
			decisions.forEach(decision -> reviews.add(new ComplianceReportResponse.Review(
					changeRequest.getTitle(),
					nameOf(reviewers.get(decision.getApproverId())),
					decision.getApproverRole(),
					decision.getDecision(),
					decision.getComment(),
					decision.getCreatedAt(),
					decision.isInvalidated())));
		}
		return reviews;
	}

	private ComplianceReportResponse.Checks checksOf(UUID commitId, Instant approvedAt) {
		ComplianceCheckRun run = (approvedAt == null
				? runs.findFirstByCommitIdOrderByStartedAtDesc(commitId)
				: runs.findFirstByCommitIdAndStartedAtLessThanEqualOrderByStartedAtDesc(commitId, approvedAt)).orElse(null);
		if (run == null) {
			return null;
		}
		List<ComplianceCheckResult> found = results.findAllByRunIdOrderByIdAsc(run.getId());
		Map<UUID, ComplianceRuleVersion> rules = ruleVersions
				.findAllById(found.stream().map(ComplianceCheckResult::getRuleVersionId).distinct().toList()).stream()
				.collect(Collectors.toMap(ComplianceRuleVersion::getId, Function.identity()));
		return new ComplianceReportResponse.Checks(run.getId(), run.getStartedAt(), run.isPassedGating(), found.stream()
				.map(result -> {
					ComplianceRuleVersion rule = rules.get(result.getRuleVersionId());
					return new ComplianceReportResponse.Result(
							rule == null ? "Compliance rule" : rule.getName(),
							rule == null ? 0 : rule.getVersionNumber(),
							result.getSeverity(),
							result.getStatus(),
							result.getExplanation());
				})
				.sorted(Comparator.comparing(ComplianceReportResponse.Result::ruleName, String.CASE_INSENSITIVE_ORDER))
				.toList());
	}

	/** FR-7.6 (Should): Export a version's compliance report as PDF or CSV. The export is recorded. */
	@Transactional
	public ExportedFileResponse exportReport(UUID actorId, UUID documentId, UUID commitId, ComplianceReportFormat format) {
		requireFormat(format);
		ComplianceReportResponse report = generateComplianceReport(actorId, documentId, commitId);
		ComplianceReport record = new ComplianceReport();
		record.setId(UUID.randomUUID());
		record.setDocumentId(documentId);
		record.setCommitId(commitId);
		record.setGeneratedById(actorId);
		record.setApproverId(report.approval() == null ? null : report.approval().approverId());
		record.setApprovedAt(report.approval() == null ? null : report.approval().approvedAt());
		record.setCheckRunId(report.checks() == null ? null : report.checks().runId());
		record.setFormat(format);
		record.setGeneratedAt(report.generatedAt());
		reports.save(record);
		auditLog.record(AuditEvent.of(actorId, AuditAction.EXPORT, documentId, "Exported a compliance report as " + format)
				.commit(commitId)
				.target("COMPLIANCE_REPORT", record.getId()));
		return file(report.documentTitle() + " compliance report " + shortId(commitId), format,
				format == ComplianceReportFormat.CSV ? reportCsv(report) : reportPdf(report));
	}

	/** FR-7.6 (Should): Export every entry of a document's audit log that matches the filter. The export is recorded. */
	@Transactional
	public ExportedFileResponse exportAuditLog(
			UUID actorId, UUID documentId, AuditLog.Filter filter, ComplianceReportFormat format) {
		requireFormat(format);
		Document document = findReportableDocument(actorId, documentId);
		requireDateRange(filter);
		List<AuditEntryResponse> found = toResponses(auditLog.find(documentId, filter, null));
		auditLog.record(AuditEvent.of(actorId, AuditAction.EXPORT, documentId, "Exported the audit log as " + format)
				.target("AUDIT_LOG", documentId)
				.detail("entries", found.size()));
		return file(document.getTitle() + " audit log", format,
				format == ComplianceReportFormat.CSV ? auditLogCsv(found) : auditLogPdf(document, found));
	}

	private static byte[] auditLogCsv(List<AuditEntryResponse> found) {
		List<List<String>> rows = new ArrayList<>();
		rows.add(List.of("Sequence", "Time", "User", "Email", "Action", "Result", "Version", "Description",
				"Previous hash", "Entry hash"));
		found.forEach(entry -> rows.add(List.of(
				String.valueOf(entry.sequence()), ReportFile.time(entry.occurredAt()), entry.actorName(),
				text(entry.actorEmail()), entry.action().name(), text(entry.result()), text(entry.commitId()),
				text(entry.summary()), text(entry.previousHash()), text(entry.entryHash()))));
		return ReportFile.csv(rows);
	}

	private static byte[] auditLogPdf(Document document, List<AuditEntryResponse> found) {
		return new ReportFile()
				.heading("Audit log: " + document.getTitle())
				.paragraph("Generated " + ReportFile.time(Instant.now()) + ". "
						+ found.size() + (found.size() == 1 ? " entry" : " entries") + ", newest first. "
						+ "The CSV export also has each entry's hash.")
				.table(List.of("Time", "User", "Action", "Description", "Version"), found.stream()
						.map(entry -> List.of(
								"#" + entry.sequence() + "\n" + ReportFile.time(entry.occurredAt()),
								entry.actorName(),
								label(entry.action()) + (AuditEvent.SUCCESS.equals(entry.result()) ? "" : "\n" + entry.result()),
								text(entry.summary()),
								entry.commitId() == null ? "" : shortId(entry.commitId())))
						.toList())
				.pdf("Audit log: " + document.getTitle(), "audit log");
	}

	private static byte[] reportCsv(ComplianceReportResponse report) {
		List<List<String>> rows = new ArrayList<>();
		rows.add(List.of("Section", "Item", "Person", "Time", "Status", "Details"));
		ComplianceReportResponse.Version version = report.version();
		rows.add(List.of("Report", report.documentTitle(), "", ReportFile.time(report.generatedAt()), "", "Generated"));
		rows.add(List.of("Version", version.commitId().toString(), version.authorName(),
				ReportFile.time(version.createdAt()), text(version.branchName()), text(version.rationale())));
		ComplianceReportResponse.Approval approval = report.approval();
		rows.add(approval == null
				? List.of("Approval", "", "", "", "Not approved", "")
				: List.of("Approval", version.commitId().toString(), approval.approverName(),
						ReportFile.time(approval.approvedAt()), approvalStatus(approval), ""));
		report.reviews().forEach(review -> rows.add(List.of("Review", review.changeRequestTitle(), review.reviewerName(),
				ReportFile.time(review.decidedAt()), reviewStatus(review), text(review.comment()))));
		if (report.checks() == null) {
			rows.add(List.of("Compliance checks", "", "", "", "Not run", ""));
		} else {
			rows.add(List.of("Compliance checks", "All gating rules", "", ReportFile.time(report.checks().ranAt()),
					report.checks().passedGating() ? "PASS" : "FAIL", ""));
			report.checks().results().forEach(result -> rows.add(List.of("Compliance checks", ruleLabel(result), "",
					ReportFile.time(report.checks().ranAt()), result.status().name(),
					label(result.severity()) + ": " + text(result.explanation()))));
		}
		report.history().forEach(entry -> rows.add(List.of("Change history", entry.commitId().toString(), entry.authorName(),
				ReportFile.time(entry.createdAt()), text(entry.branchName()), text(entry.rationale()))));
		return ReportFile.csv(rows);
	}

	private static byte[] reportPdf(ComplianceReportResponse report) {
		ComplianceReportResponse.Version version = report.version();
		ComplianceReportResponse.Approval approval = report.approval();
		ReportFile file = new ReportFile()
				.heading("Compliance report: " + report.documentTitle())
				.paragraph("Version " + version.commitId() + ", saved on " + text(version.branchName()) + " by "
						+ version.authorName() + " at " + ReportFile.time(version.createdAt()) + ".")
				.paragraph("Change description: " + text(version.rationale()))
				.paragraph("Report generated " + ReportFile.time(report.generatedAt()) + ".")
				.heading("Approval")
				.paragraph(approval == null
						? "This version has no recorded approval."
						: "Approved by " + approval.approverName() + " at " + ReportFile.time(approval.approvedAt()) + ". "
								+ approvalStatus(approval) + ".");
		if (!report.reviews().isEmpty()) {
			file.table(List.of("Change request", "Reviewer", "Decision", "Time", "Comment"), report.reviews().stream()
					.map(review -> List.of(review.changeRequestTitle(),
							review.reviewerName() + (review.role() == null ? "" : "\n" + label(review.role())),
							reviewStatus(review), ReportFile.time(review.decidedAt()), text(review.comment())))
					.toList());
		}
		file.heading("Compliance checks");
		if (report.checks() == null) {
			file.paragraph(approval == null
					? "No compliance checks have run on this version."
					: "No compliance checks had run on this version when it was approved.");
		} else {
			file.paragraph((approval == null ? "Latest run: " : "Results at the time of approval, from the run at ")
					+ ReportFile.time(report.checks().ranAt()) + ". Gating rules: "
					+ (report.checks().passedGating() ? "passed." : "failed."));
			if (report.checks().results().isEmpty()) {
				file.paragraph("No rules were enabled.");
			} else {
				file.table(List.of("Rule", "Severity", "Result", "Explanation"), report.checks().results().stream()
						.map(result -> List.of(ruleLabel(result), label(result.severity()), label(result.status()),
								text(result.explanation())))
						.toList());
			}
		}
		return file.heading("Change history")
				.table(List.of("Time", "Author", "Branch and version", "Rationale"), report.history().stream()
						.map(entry -> List.of(ReportFile.time(entry.createdAt()), entry.authorName(),
								text(entry.branchName()) + "\n" + shortId(entry.commitId()), text(entry.rationale())))
						.toList())
				.pdf("Compliance report: " + report.documentTitle(), "version " + shortId(version.commitId()));
	}

	private static String approvalStatus(ComplianceReportResponse.Approval approval) {
		return approval.isCurrent() ? "Current approved version" : "Since replaced by another approved version";
	}

	private static String reviewStatus(ComplianceReportResponse.Review review) {
		return label(review.decision()) + (review.isInvalidated() ? " (invalidated)" : "");
	}

	private static String ruleLabel(ComplianceReportResponse.Result result) {
		return result.ruleName() + " (v" + result.ruleVersion() + ")";
	}

	private static ExportedFileResponse file(String name, ComplianceReportFormat format, byte[] content) {
		return new ExportedFileResponse(
				DocumentService.cleanFileName(name) + "." + format.name().toLowerCase(Locale.ROOT),
				format == ComplianceReportFormat.CSV ? "text/csv" : "application/pdf",
				Base64.getEncoder().encodeToString(content));
	}

	private List<AuditEntryResponse> toResponses(List<AuditEntry> found) {
		Map<UUID, User> actors = usersById(found.stream().map(AuditEntry::getActorId).toList());
		Map<UUID, String> rationales = commits
				.findAllById(found.stream().map(AuditEntry::getCommitId).filter(Objects::nonNull).distinct().toList()).stream()
				.collect(Collectors.toMap(Commit::getId, commit -> text(commit.getRationale())));
		return found.stream()
				.map(entry -> {
					User actor = entry.getActorId() == null ? null : actors.get(entry.getActorId());
					return new AuditEntryResponse(
							entry.getId(),
							entry.getSequence(),
							entry.getActorId(),
							nameOf(actor),
							actor == null ? null : actor.getEmail(),
							entry.getAction(),
							entry.getDocumentId(),
							entry.getCommitId(),
							entry.getCommitId() == null ? null : rationales.get(entry.getCommitId()),
							entry.getResult(),
							entry.getDetails() == null ? "" : text(entry.getDetails().get("summary")),
							entry.getOccurredAt(),
							entry.getPreviousHash(),
							entry.getEntryHash());
				})
				.toList();
	}

	private Document findReportableDocument(UUID actorId, UUID documentId) {
		accessService.requireDocumentPermission(actorId, documentId, Permission.EXPORT_REPORTS);
		return documents.findById(documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
	}

	private Map<UUID, User> usersById(Collection<UUID> ids) {
		return users.findAllById(ids.stream().filter(Objects::nonNull).distinct().toList()).stream()
				.collect(Collectors.toMap(User::getId, Function.identity()));
	}

	private Map<UUID, String> branchNames(UUID documentId) {
		return branches.findAllByDocumentId(documentId).stream().collect(Collectors.toMap(Branch::getId, Branch::getName));
	}

	private static String nameOf(User user) {
		if (user == null) {
			return "Unknown user";
		}
		return user.getDisplayName() == null || user.getDisplayName().isBlank() ? user.getEmail() : user.getDisplayName();
	}

	private static String label(Enum<?> value) {
		String words = value == null ? "" : value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
		return words.isEmpty() ? words : Character.toUpperCase(words.charAt(0)) + words.substring(1);
	}

	private static String shortId(UUID id) {
		return id.toString().substring(0, 8);
	}

	private static String text(Object value) {
		return value == null ? "" : value.toString();
	}

	private static void requireFormat(ComplianceReportFormat format) {
		if (format == null) {
			throw badRequest("Choose PDF or CSV");
		}
	}

	private static void requireDateRange(AuditLog.Filter filter) {
		if (filter.since() != null && filter.until() != null && filter.since().isAfter(filter.until())) {
			throw badRequest("The start of the date range must not be after its end");
		}
	}

	private static ResponseStatusException badRequest(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}
}
