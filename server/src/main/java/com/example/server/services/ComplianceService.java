package com.example.server.services;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.example.server.audit.AuditEvent;
import com.example.server.audit.AuditLog;
import com.example.server.compliance.dto.ComplianceCheckResultResponse;
import com.example.server.compliance.dto.ComplianceCheckRunResponse;
import com.example.server.compliance.dto.ComplianceRuleRequest;
import com.example.server.compliance.dto.ComplianceRuleResponse;
import com.example.server.compliance.dto.ComplianceRuleVersionResponse;
import com.example.server.compliance.dto.DraftComplianceCheckRequest;
import com.example.server.compliance.dto.DraftComplianceCheckResponse;
import com.example.server.compliance.dto.SetComplianceRuleEnabledRequest;
import com.example.server.entities.Branch;
import com.example.server.entities.ChangeRequest;
import com.example.server.entities.Commit;
import com.example.server.entities.ComplianceCheckResult;
import com.example.server.entities.ComplianceCheckRun;
import com.example.server.entities.ComplianceRule;
import com.example.server.entities.ComplianceRuleVersion;
import com.example.server.entities.DocumentBlock;
import com.example.server.paging.PageRequests;
import com.example.server.paging.PageResponse;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import com.example.server.repositories.CommitRepository;
import com.example.server.repositories.ComplianceCheckResultRepository;
import com.example.server.repositories.ComplianceCheckRunRepository;
import com.example.server.repositories.ComplianceRuleRepository;
import com.example.server.repositories.ComplianceRuleVersionRepository;
import com.example.server.repositories.DocumentBlockRepository;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.example.server.entities.EntityEnums.AuditAction;
import static com.example.server.entities.EntityEnums.ChangeRequestStatus;
import static com.example.server.entities.EntityEnums.CheckResultStatus;
import static com.example.server.entities.EntityEnums.CheckTrigger;
import static com.example.server.entities.EntityEnums.DocumentBlockType;
import static com.example.server.entities.EntityEnums.Permission;
import static com.example.server.entities.EntityEnums.RuleSeverity;
import static com.example.server.entities.EntityEnums.RuleType;

@Service
public class ComplianceService {
	private static final int MAX_NAME_LENGTH = 120;
	private static final int MAX_DESCRIPTION_LENGTH = 1000;
	private static final int MAX_RULE_TEXT_LENGTH = 500;
	private static final int MAX_DRAFT_BLOCKS = 5000;
	private static final int MAX_DRAFT_TEXT_LENGTH = 2_000_000;
	private static final int MAX_CLAUSE_NUMBER_LENGTH = 50;
	private static final List<String> FORMATS = List.of("UPPERCASE_HEADINGS", "CLAUSE_NUMBERING");
	private static final Pattern WORD_PATTERN = Pattern.compile("[\\p{L}\\p{N}]+(?:['’][\\p{L}\\p{N}]+)*");
	private static final Pattern SENTENCE_PATTERN = Pattern.compile("[.!?]+(?:\\s|$)");

	private final ComplianceRuleRepository rules;
	private final ComplianceRuleVersionRepository versions;
	private final ComplianceCheckRunRepository runs;
	private final ComplianceCheckResultRepository results;
	private final DocumentBlockRepository blocks;
	private final CommitRepository commits;
	private final ChangeRequestRepository changeRequests;
	private final BranchRepository branches;
	private final AccessService accessService;
	private final AuditLog auditLog;

	public ComplianceService(
			ComplianceRuleRepository rules,
			ComplianceRuleVersionRepository versions,
			ComplianceCheckRunRepository runs,
			ComplianceCheckResultRepository results,
			DocumentBlockRepository blocks,
			CommitRepository commits,
			ChangeRequestRepository changeRequests,
			BranchRepository branches,
			AccessService accessService,
			AuditLog auditLog) {
		this.rules = rules;
		this.versions = versions;
		this.runs = runs;
		this.results = results;
		this.blocks = blocks;
		this.commits = commits;
		this.changeRequests = changeRequests;
		this.branches = branches;
		this.accessService = accessService;
		this.auditLog = auditLog;
	}

	@Transactional(readOnly = true)
	public List<ComplianceRuleResponse> getRules(UUID actorId, UUID documentId) {
		accessService.requireDocumentAccess(actorId, documentId);
		return rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId)
				.stream()
				.map(this::toRuleResponse)
				.toList();
	}

	@Transactional(readOnly = true)
	public ComplianceRuleResponse getRule(UUID actorId, UUID documentId, UUID ruleId) {
		accessService.requireDocumentAccess(actorId, documentId);
		return toRuleResponse(findDocumentRule(documentId, ruleId));
	}

	@Transactional
	public ComplianceRuleResponse createComplianceRule(
			UUID actorId,
			UUID documentId,
			ComplianceRuleRequest request) {
		accessService.requireComplianceManager(actorId, documentId);
		ValidatedRule validated = validateRuleRequest(request);
		Instant now = Instant.now();

		ComplianceRule rule = new ComplianceRule();
		rule.setId(UUID.randomUUID());
		rule.setDocumentId(documentId);
		rule.setName(validated.name());
		rule.setDescription(validated.description());
		rule.setType(validated.type());
		rule.setSeverity(validated.severity());
		rule.setEnabled(true);
		rule.setCreatedById(actorId);
		rule.setCreatedAt(now);
		rule.setCurrentVersionId(UUID.randomUUID());

		ComplianceRuleVersion version = createVersion(rule, validated, 1, true, actorId, now);
		versions.save(version);
		auditRuleChange(actorId, rule, version, "Created");
		return toRuleResponse(rules.save(rule), version);
	}

	@Transactional
	public ComplianceRuleResponse updateComplianceRule(
			UUID actorId,
			UUID documentId,
			UUID ruleId,
			ComplianceRuleRequest request) {
		accessService.requireComplianceManager(actorId, documentId);
		ComplianceRule rule = findDocumentRule(documentId, ruleId);
		ValidatedRule validated = validateRuleRequest(request);
		ComplianceRuleVersion current = findCurrentVersion(rule);

		rule.setName(validated.name());
		rule.setDescription(validated.description());
		rule.setType(validated.type());
		rule.setSeverity(validated.severity());
		rule.setCurrentVersionId(UUID.randomUUID());
		ComplianceRuleVersion next = createVersion(
				rule,
				validated,
				current.getVersionNumber() + 1,
				rule.isEnabled(),
				actorId,
				Instant.now());
		versions.save(next);
		auditRuleChange(actorId, rule, next, "Changed");
		return toRuleResponse(rules.save(rule), next);
	}

	@Transactional
	public ComplianceRuleResponse setRuleEnabled(
			UUID actorId,
			UUID documentId,
			UUID ruleId,
			SetComplianceRuleEnabledRequest request) {
		accessService.requireComplianceManager(actorId, documentId);
		ComplianceRule rule = findDocumentRule(documentId, ruleId);
		if (request == null) {
			throw badRequest("An enabled value is required");
		}
		ComplianceRuleVersion current = findCurrentVersion(rule);
		if (rule.isEnabled() == request.enabled()) {
			return toRuleResponse(rule, current);
		}

		ValidatedRule validated = new ValidatedRule(
				current.getName(),
				current.getDescription(),
				current.getType(),
				current.getSeverity(),
				current.getConfig());
		rule.setEnabled(request.enabled());
		rule.setCurrentVersionId(UUID.randomUUID());
		ComplianceRuleVersion next = createVersion(
				rule,
				validated,
				current.getVersionNumber() + 1,
				request.enabled(),
				actorId,
				Instant.now());
		versions.save(next);
		auditRuleChange(actorId, rule, next, request.enabled() ? "Enabled" : "Disabled");
		return toRuleResponse(rules.save(rule), next);
	}

	private void auditRuleChange(UUID actorId, ComplianceRule rule, ComplianceRuleVersion version, String change) {
		auditLog.record(AuditEvent.of(actorId, AuditAction.RULE_CHANGE, rule.getDocumentId(),
						change + " the compliance rule \"" + version.getName() + "\"")
				.target("COMPLIANCE_RULE", rule.getId())
				.detail("ruleVersion", version.getVersionNumber())
				.detail("type", version.getType())
				.detail("severity", version.getSeverity()));
	}

	@Transactional(readOnly = true)
	public List<ComplianceRuleVersionResponse> getRuleVersionHistory(
			UUID actorId,
			UUID documentId,
			UUID ruleId) {
		accessService.requireDocumentAccess(actorId, documentId);
		ComplianceRule rule = findDocumentRule(documentId, ruleId);
		return versions.findAllByRuleIdOrderByVersionNumberDesc(rule.getId()).stream()
				.map(ComplianceRuleVersionResponse::from)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<ComplianceRuleVersionResponse> getRulesInForceAt(
			UUID actorId,
			UUID documentId,
			Instant at) {
		accessService.requireDocumentAccess(actorId, documentId);
		if (at == null) {
			throw badRequest("A point in time is required");
		}

		List<ComplianceRuleVersionResponse> inForce = new ArrayList<>();
		for (ComplianceRule rule : rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId)) {
			versions.findAllByRuleIdAndChangedAtLessThanEqualOrderByVersionNumberDesc(rule.getId(), at)
					.stream()
					.findFirst()
					.filter(ComplianceRuleVersion::isEnabled)
					.map(ComplianceRuleVersionResponse::from)
					.ifPresent(inForce::add);
		}
		return inForce;
	}

	@Transactional(readOnly = true)
	public PageResponse<ComplianceCheckRunResponse> getCheckResults(UUID actorId, UUID documentId, int page, int size) {
		accessService.requireDocumentAccess(actorId, documentId);
		Page<ComplianceCheckRun> documentRuns = runs.findAllByDocumentId(
				documentId, PageRequests.newestFirst(page, size, "startedAt"));
		List<UUID> runIds = documentRuns.stream().map(ComplianceCheckRun::getId).toList();
		Map<UUID, List<ComplianceCheckResult>> resultsByRun = results.findAllByRunIdInOrderByIdAsc(runIds)
				.stream()
				.collect(Collectors.groupingBy(ComplianceCheckResult::getRunId));
		Map<UUID, ComplianceRuleVersion> versionsById = versions.findAllById(
						resultsByRun.values().stream().flatMap(Collection::stream)
								.map(ComplianceCheckResult::getRuleVersionId).distinct().toList())
				.stream()
				.collect(Collectors.toMap(ComplianceRuleVersion::getId, version -> version));

		return PageResponse.from(documentRuns, run -> ComplianceCheckRunResponse.from(
				run,
				resultsByRun.getOrDefault(run.getId(), List.of()).stream()
						.map(result -> toResultResponse(
								result,
								versionsById.get(result.getRuleVersionId())))
						.toList()));
	}

	@Transactional
	public ComplianceCheckRunResponse runChecksOnCommit(UUID actorId, UUID commitId) {
		Commit commit = commits.findById(commitId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commit not found"));
		accessService.requireDocumentAccess(actorId, commit.getDocumentId());
		return executeChecks(commit, null, CheckTrigger.COMMIT, actorId);
	}

	@Transactional
	public ComplianceCheckRunResponse runChecksOnChangeRequest(UUID actorId, UUID changeRequestId) {
		ChangeRequest changeRequest = findChangeRequest(changeRequestId);
		accessService.requireDocumentAccess(actorId, changeRequest.getDocumentId());
		return executeChangeRequestChecks(actorId, changeRequest, CheckTrigger.CHANGE_REQUEST);
	}

	@Transactional
	public ComplianceCheckRunResponse rerunChecks(UUID actorId, UUID documentId, UUID runId) {
		// Every role but Auditor may comment, and auditors only read (FR-7.7).
		accessService.requireDocumentPermission(actorId, documentId, Permission.COMMENT);
		ComplianceCheckRun original = runs.findByIdAndDocumentId(runId, documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compliance check run not found"));
		if (original.getChangeRequestId() != null) {
			ChangeRequest changeRequest = findChangeRequest(original.getChangeRequestId());
			if (!documentId.equals(changeRequest.getDocumentId())) {
				throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Change request not found");
			}
			return executeChangeRequestChecks(actorId, changeRequest, CheckTrigger.MANUAL);
		}

		Commit commit = commits.findById(original.getCommitId())
				.filter(found -> documentId.equals(found.getDocumentId()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commit not found"));
		return executeChecks(commit, null, CheckTrigger.MANUAL, actorId);
	}

	/**
	 * Evaluates unsaved editor content against the document's enabled rules (FR-5.4 preview).
	 * Nothing is persisted: the run that counts for merge gating is still the one recorded on commit.
	 */
	@Transactional(readOnly = true)
	public DraftComplianceCheckResponse checkDraft(
			UUID actorId,
			UUID documentId,
			DraftComplianceCheckRequest request) {
		accessService.requireDocumentAccess(actorId, documentId);
		List<DocumentBlock> draftBlocks = toDraftBlocks(request);
		Map<UUID, Integer> blockIndexes = new HashMap<>();
		for (int index = 0; index < draftBlocks.size(); index++) {
			blockIndexes.put(draftBlocks.get(index).getId(), index);
		}

		List<DraftComplianceCheckResponse.Result> draftResults = new ArrayList<>();
		for (ComplianceRule rule : rules.findAllByDocumentIdOrderByCreatedAtDesc(documentId)) {
			if (!rule.isEnabled()) {
				continue;
			}
			ComplianceRuleVersion version = findCurrentVersion(rule);
			ComplianceCheckResult result = evaluateRule(version, null, draftBlocks);
			draftResults.add(new DraftComplianceCheckResponse.Result(
					rule.getId(),
					version.getId(),
					version.getName(),
					version.getVersionNumber(),
					result.getStatus(),
					result.getSeverity(),
					result.getBlockId() == null ? null : blockIndexes.get(result.getBlockId()),
					result.getLocationStart(),
					result.getLocationEnd(),
					result.getExplanation()));
		}
		boolean passedGating = draftResults.stream()
				.noneMatch(result -> result.status() == CheckResultStatus.FAIL
						&& result.severity() == RuleSeverity.GATING);
		return new DraftComplianceCheckResponse(
				documentId, passedGating, Instant.now(), draftBlocks.size(), draftResults);
	}

	private static List<DocumentBlock> toDraftBlocks(DraftComplianceCheckRequest request) {
		if (request == null || request.blocks() == null) {
			throw badRequest("Document blocks are required");
		}
		if (request.blocks().size() > MAX_DRAFT_BLOCKS) {
			throw badRequest("A document can have no more than " + MAX_DRAFT_BLOCKS + " blocks");
		}
		List<DocumentBlock> draftBlocks = new ArrayList<>(request.blocks().size());
		long totalLength = 0;
		for (DraftComplianceCheckRequest.Block block : request.blocks()) {
			if (block == null || block.type() == null) {
				throw badRequest("Every document block needs a type");
			}
			String text = block.text() == null ? "" : block.text();
			totalLength += text.length();
			if (totalLength > MAX_DRAFT_TEXT_LENGTH) {
				throw badRequest("The document is too large to check");
			}
			String clauseNumber = block.clauseNumber() == null || block.clauseNumber().isBlank()
					? null
					: block.clauseNumber().trim();
			if (clauseNumber != null && clauseNumber.length() > MAX_CLAUSE_NUMBER_LENGTH) {
				throw badRequest("Clause numbers must be no more than " + MAX_CLAUSE_NUMBER_LENGTH + " characters");
			}

			DocumentBlock draftBlock = new DocumentBlock();
			draftBlock.setId(UUID.randomUUID());
			draftBlock.setType(block.type());
			draftBlock.setPosition(draftBlocks.size());
			draftBlock.setClauseNumber(block.type() == DocumentBlockType.CLAUSE ? clauseNumber : null);
			draftBlock.setContent(text);
			draftBlocks.add(draftBlock);
		}
		return draftBlocks;
	}

	@Transactional
	public void runChecksForChangeRequestsOnBranch(UUID actorId, UUID branchId) {
		for (ChangeRequest changeRequest : changeRequests.findAllBySourceBranchIdAndStatus(
				branchId,
				ChangeRequestStatus.OPEN)) {
			executeChangeRequestChecks(actorId, changeRequest, CheckTrigger.CHANGE_REQUEST);
		}
	}

	private ComplianceCheckRunResponse executeChangeRequestChecks(
			UUID actorId,
			ChangeRequest changeRequest,
			CheckTrigger trigger) {
		Branch source = findBranch(changeRequest.getSourceBranchId());
		if (!changeRequest.getDocumentId().equals(source.getDocumentId())) {
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Change request source branch belongs to a different document");
		}
		if (source.getHeadCommitId() == null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Change request source branch has no commit to evaluate");
		}
		Commit commit = commits.findById(source.getHeadCommitId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
						"Change request source branch head commit was not found"));
		return executeChecks(commit, changeRequest, trigger, actorId);
	}

	private ComplianceCheckRunResponse executeChecks(
			Commit commit,
			ChangeRequest changeRequest,
			CheckTrigger trigger,
			UUID actorId) {
		Instant startedAt = Instant.now();
		ComplianceCheckRun run = new ComplianceCheckRun();
		run.setId(UUID.randomUUID());
		run.setDocumentId(commit.getDocumentId());
		run.setCommitId(commit.getId());
		run.setChangeRequestId(changeRequest == null ? null : changeRequest.getId());
		run.setTrigger(trigger);
		run.setTriggeredById(actorId);
		run.setStartedAt(startedAt);
		run.setPassedGating(true);
		runs.save(run);

		List<DocumentBlock> documentBlocks = blocks.findAllByCommitIdOrderByPositionAsc(commit.getId());
		List<ComplianceCheckResult> checkResults = new ArrayList<>();
		for (ComplianceRule rule : rules.findAllByDocumentIdOrderByCreatedAtDesc(commit.getDocumentId())) {
			if (!rule.isEnabled()) {
				continue;
			}
			ComplianceRuleVersion version = findCurrentVersion(rule);
			ComplianceCheckResult result = evaluateRule(version, run.getId(), documentBlocks);
			checkResults.add(result);
		}
		if (!checkResults.isEmpty()) {
			results.saveAll(checkResults);
		}
		run.setPassedGating(checkResults.stream()
				.noneMatch(result -> result.getStatus() == CheckResultStatus.FAIL
						&& result.getSeverity() == RuleSeverity.GATING));
		run.setCompletedAt(Instant.now());
		ComplianceCheckRun savedRun = runs.save(run);
		return ComplianceCheckRunResponse.from(
				savedRun,
				checkResults.stream()
						.map(result -> toResultResponse(result, findVersion(result.getRuleVersionId())))
						.toList());
	}

	private ComplianceCheckResult evaluateRule(
			ComplianceRuleVersion version,
			UUID runId,
			List<DocumentBlock> documentBlocks) {
		RuleEvaluation evaluation = switch (version.getType()) {
			case REQUIRED_SECTION -> evaluateRequiredSection(version.getConfig(), documentBlocks);
			case MANDATORY_TEXT -> evaluateTextPresence(version.getConfig(), documentBlocks, true);
			case BANNED_TEXT -> evaluateTextPresence(version.getConfig(), documentBlocks, false);
			case FORMATTING -> evaluateFormatting(version.getConfig(), documentBlocks);
			case TERMINOLOGY -> evaluateTerminology(version.getConfig(), documentBlocks);
			case READABILITY -> evaluateReadability(version.getConfig(), documentBlocks);
			case AI_ADVISORY -> throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"AI advisory rules are not supported");
		};

		ComplianceCheckResult result = new ComplianceCheckResult();
		result.setId(UUID.randomUUID());
		result.setRunId(runId);
		result.setRuleVersionId(version.getId());
		result.setStatus(evaluation.passed() ? CheckResultStatus.PASS : CheckResultStatus.FAIL);
		result.setSeverity(version.getSeverity());
		result.setBlockId(evaluation.blockId());
		result.setLocationStart(evaluation.locationStart());
		result.setLocationEnd(evaluation.locationEnd());
		result.setExplanation(evaluation.explanation());
		return result;
	}

	private RuleEvaluation evaluateRequiredSection(
			Map<String, Object> config,
			List<DocumentBlock> documentBlocks) {
		String heading = stringConfig(config, "heading");
		for (DocumentBlock block : documentBlocks) {
			if (block.getType() == DocumentBlockType.HEADING
					&& indexOfIgnoreCase(extractText(block.getContent()), heading) >= 0) {
				return passed(block, "Required section \"" + heading + "\" was found.");
			}
		}
		return failedAtStart(documentBlocks,
				"Required section \"" + heading + "\" was not found in the document.");
	}

	private RuleEvaluation evaluateTextPresence(
			Map<String, Object> config,
			List<DocumentBlock> documentBlocks,
			boolean mustBePresent) {
		String text = stringConfig(config, "text");
		for (DocumentBlock block : documentBlocks) {
			String blockText = extractText(block.getContent());
			int index = indexOfIgnoreCase(blockText, text);
			if (index >= 0) {
				if (mustBePresent) {
					return new RuleEvaluation(true, block.getId(), index, index + text.length(),
							"Required text was found.");
				}
				return new RuleEvaluation(false, block.getId(), index, index + text.length(),
						"Prohibited text was found.");
			}
		}
		if (mustBePresent) {
			return failedAtStart(documentBlocks, "Required text was not found in the document.");
		}
		return passedAtStart(documentBlocks, "Prohibited text was not found.");
	}

	private RuleEvaluation evaluateFormatting(Map<String, Object> config, List<DocumentBlock> documentBlocks) {
		String format = stringConfig(config, "format");
		if (format.equals("UPPERCASE_HEADINGS")) {
			List<DocumentBlock> headings = documentBlocks.stream()
					.filter(block -> block.getType() == DocumentBlockType.HEADING)
					.toList();
			for (DocumentBlock block : headings) {
				String text = extractText(block.getContent());
				if (!text.equals(text.toUpperCase(Locale.ROOT))) {
					return new RuleEvaluation(false, block.getId(), 0, text.length(),
							"Headings must use uppercase text.");
				}
			}
			return headings.isEmpty()
					? failedAtStart(documentBlocks, "No headings were found to check for uppercase formatting.")
					: passed(headings.get(0), "All headings use uppercase text.");
		}

		List<DocumentBlock> clauses = documentBlocks.stream()
				.filter(block -> block.getType() == DocumentBlockType.CLAUSE)
				.toList();
		for (DocumentBlock block : clauses) {
			if (block.getClauseNumber() == null || block.getClauseNumber().isBlank()) {
				return new RuleEvaluation(false, block.getId(), 0, extractText(block.getContent()).length(),
						"Every clause must have a clause number.");
			}
		}
		return clauses.isEmpty()
				? failedAtStart(documentBlocks, "No clauses were found to check for clause numbering.")
				: passed(clauses.get(0), "All clauses have a clause number.");
	}

	private RuleEvaluation evaluateTerminology(Map<String, Object> config, List<DocumentBlock> documentBlocks) {
		String preferredTerm = stringConfig(config, "preferredTerm");
		List<String> alternatives = stringListConfig(config, "alternatives");
		for (DocumentBlock block : documentBlocks) {
			String text = extractText(block.getContent());
			for (String alternative : alternatives) {
				int index = indexOfIgnoreCase(text, alternative);
				if (index >= 0) {
					return new RuleEvaluation(false, block.getId(), index, index + alternative.length(),
							"Use \"" + preferredTerm + "\" instead of \"" + alternative + "\".");
				}
			}
		}
		return passedAtStart(documentBlocks, "No disallowed terminology was found.");
	}

	private RuleEvaluation evaluateReadability(Map<String, Object> config, List<DocumentBlock> documentBlocks) {
		double maxGradeLevel = numberConfig(config, "maxGradeLevel");
		for (DocumentBlock block : documentBlocks) {
			String text = extractText(block.getContent());
			if (text.isBlank()) {
				continue;
			}
			double gradeLevel = readabilityGradeLevel(text);
			if (gradeLevel > maxGradeLevel) {
				return new RuleEvaluation(false, block.getId(), 0, text.length(),
						String.format(Locale.ROOT, "Readability grade %.1f exceeds the maximum of %.1f.",
								gradeLevel, maxGradeLevel));
			}
		}
		if (documentBlocks.stream().allMatch(block -> extractText(block.getContent()).isBlank())) {
			return failedAtStart(documentBlocks, "No document text was available for readability evaluation.");
		}
		return passedAtStart(documentBlocks, "Readability is within the configured maximum grade level.");
	}

	private ComplianceRuleVersion createVersion(
			ComplianceRule rule,
			ValidatedRule validated,
			int versionNumber,
			boolean enabled,
			UUID actorId,
			Instant changedAt) {
		ComplianceRuleVersion version = new ComplianceRuleVersion();
		version.setId(rule.getCurrentVersionId());
		version.setRuleId(rule.getId());
		version.setVersionNumber(versionNumber);
		version.setName(validated.name());
		version.setDescription(validated.description());
		version.setType(validated.type());
		version.setConfig(validated.config());
		version.setSeverity(validated.severity());
		version.setEnabled(enabled);
		version.setChangedById(actorId);
		version.setChangedAt(changedAt);
		return version;
	}

	private ComplianceRuleResponse toRuleResponse(ComplianceRule rule) {
		return toRuleResponse(rule, findCurrentVersion(rule));
	}

	private static ComplianceRuleResponse toRuleResponse(
			ComplianceRule rule,
			ComplianceRuleVersion version) {
		return ComplianceRuleResponse.from(rule, version);
	}

	private ComplianceCheckResultResponse toResultResponse(
			ComplianceCheckResult result,
			ComplianceRuleVersion version) {
		if (version == null) {
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Compliance result references a missing rule version");
		}
		return ComplianceCheckResultResponse.from(result, version.getRuleId(), version.getName(),
				version.getVersionNumber());
	}

	private ComplianceRule findDocumentRule(UUID documentId, UUID ruleId) {
		return rules.findByIdAndDocumentId(ruleId, documentId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compliance rule not found"));
	}

	private ChangeRequest findChangeRequest(UUID changeRequestId) {
		return changeRequests.findById(changeRequestId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Change request not found"));
	}

	private Branch findBranch(UUID branchId) {
		return branches.findById(branchId)
				.filter(branch -> !branch.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
	}

	private ComplianceRuleVersion findCurrentVersion(ComplianceRule rule) {
		return findVersion(rule.getCurrentVersionId());
	}

	private ComplianceRuleVersion findVersion(UUID versionId) {
		if (versionId == null) {
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Compliance rule has no current version");
		}
		return versions.findById(versionId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
						"Compliance rule version was not found"));
	}

	private static ValidatedRule validateRuleRequest(ComplianceRuleRequest request) {
		if (request == null || request.type() == null || request.severity() == null) {
			throw badRequest("Rule name, type, and severity are required");
		}
		String name = trimRequired(request.name(), "Rule name is required", MAX_NAME_LENGTH);
		String description = request.description() == null ? "" : request.description().trim();
		if (description.length() > MAX_DESCRIPTION_LENGTH) {
			throw badRequest("Rule description must be no more than " + MAX_DESCRIPTION_LENGTH + " characters");
		}
		Map<String, Object> config = validateConfig(request.type(), request.config());
		return new ValidatedRule(name, description, request.type(), request.severity(), config);
	}

	private static Map<String, Object> validateConfig(RuleType type, Map<String, Object> config) {
		if (type == RuleType.AI_ADVISORY) {
			throw badRequest("AI advisory rules are not currently supported");
		}
		if (config == null) {
			throw badRequest("Rule configuration is required");
		}
		Map<String, Object> normalized = new HashMap<>();
		switch (type) {
			case REQUIRED_SECTION -> normalized.put("heading",
					trimRequired(stringValue(config.get("heading")), "Section heading is required", MAX_RULE_TEXT_LENGTH));
			case MANDATORY_TEXT, BANNED_TEXT -> normalized.put("text",
					trimRequired(stringValue(config.get("text")), "Rule text is required", MAX_RULE_TEXT_LENGTH));
			case FORMATTING -> {
				String format = stringValue(config.get("format"));
				if (!FORMATS.contains(format)) {
					throw badRequest("Choose a supported formatting rule");
				}
				normalized.put("format", format);
			}
			case TERMINOLOGY -> {
				normalized.put("preferredTerm", trimRequired(
						stringValue(config.get("preferredTerm")),
						"Preferred term is required",
						MAX_RULE_TEXT_LENGTH));
				List<String> alternatives = stringListConfig(config, "alternatives").stream()
						.map(value -> trimRequired(value, "Terminology alternatives cannot be blank", MAX_RULE_TEXT_LENGTH))
						.distinct()
						.toList();
				if (alternatives.isEmpty()) {
					throw badRequest("At least one disallowed term is required");
				}
				normalized.put("alternatives", alternatives);
			}
			case READABILITY -> {
				Object value = config.get("maxGradeLevel");
				if (!(value instanceof Number number)
						|| !Double.isFinite(number.doubleValue())
						|| number.doubleValue() < 0
						|| number.doubleValue() > 20) {
					throw badRequest("Maximum grade level must be a number from 0 to 20");
				}
				normalized.put("maxGradeLevel", number.doubleValue());
			}
			case AI_ADVISORY -> throw badRequest("AI advisory rules are not currently supported");
		}
		return Map.copyOf(normalized);
	}

	private static String stringConfig(Map<String, Object> config, String key) {
		return stringValue(config.get(key));
	}

	private static List<String> stringListConfig(Map<String, Object> config, String key) {
		Object value = config.get(key);
		if (!(value instanceof List<?> list)
				|| list.stream().anyMatch(item -> !(item instanceof String))) {
			throw badRequest("Rule configuration field \"" + key + "\" must be a list of strings");
		}
		return list.stream().map(String.class::cast).toList();
	}

	private static double numberConfig(Map<String, Object> config, String key) {
		Object value = config.get(key);
		if (!(value instanceof Number number)) {
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"Stored compliance rule configuration is invalid");
		}
		return number.doubleValue();
	}

	private static String stringValue(Object value) {
		return value instanceof String text ? text : null;
	}

	private static String trimRequired(String value, String message, int maxLength) {
		if (value == null || value.isBlank()) {
			throw badRequest(message);
		}
		String trimmed = value.trim();
		if (trimmed.length() > maxLength) {
			throw badRequest(message + " (maximum " + maxLength + " characters)");
		}
		return trimmed;
	}

	private static String extractText(Object content) {
		if (content instanceof String text) {
			return text;
		}
		if (content instanceof List<?> list) {
			return list.stream().map(ComplianceService::extractText).collect(Collectors.joining(" "));
		}
		if (content instanceof Map<?, ?> map) {
			Object text = map.get("text");
			if (text instanceof String value) {
				return value;
			}
			return map.entrySet().stream()
					.filter(entry -> !List.of("type", "attrs").contains(entry.getKey()))
					.map(Map.Entry::getValue)
					.map(ComplianceService::extractText)
					.collect(Collectors.joining(" "));
		}
		return "";
	}

	private static double readabilityGradeLevel(String text) {
		java.util.regex.Matcher words = WORD_PATTERN.matcher(text);
		int wordCount = 0;
		int syllableCount = 0;
		while (words.find()) {
			wordCount++;
			syllableCount += syllables(words.group());
		}
		if (wordCount == 0) {
			return 0;
		}
		int sentenceCount = Math.max(1, countMatches(SENTENCE_PATTERN, text));
		return 0.39 * ((double) wordCount / sentenceCount)
				+ 11.8 * ((double) syllableCount / wordCount)
				- 15.59;
	}

	private static int syllables(String word) {
		String normalized = word.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
		if (normalized.isEmpty()) {
			return 1;
		}
		int count = 0;
		boolean previousWasVowel = false;
		for (int index = 0; index < normalized.length(); index++) {
			boolean isVowel = "aeiouy".indexOf(normalized.charAt(index)) >= 0;
			if (isVowel && !previousWasVowel) {
				count++;
			}
			previousWasVowel = isVowel;
		}
		if (normalized.endsWith("e") && count > 1) {
			count--;
		}
		return Math.max(1, count);
	}

	private static int countMatches(Pattern pattern, String text) {
		int count = 0;
		java.util.regex.Matcher matcher = pattern.matcher(text);
		while (matcher.find()) {
			count++;
		}
		return count;
	}

	private static int indexOfIgnoreCase(String text, String value) {
		for (int index = 0; index <= text.length() - value.length(); index++) {
			if (text.regionMatches(true, index, value, 0, value.length())) {
				return index;
			}
		}
		return -1;
	}

	private static RuleEvaluation passed(DocumentBlock block, String explanation) {
		String text = extractText(block.getContent());
		return new RuleEvaluation(true, block.getId(), 0, text.length(), explanation);
	}

	private static RuleEvaluation passedAtStart(List<DocumentBlock> documentBlocks, String explanation) {
		return resultAtStart(true, documentBlocks, explanation);
	}

	private static RuleEvaluation failedAtStart(List<DocumentBlock> documentBlocks, String explanation) {
		return resultAtStart(false, documentBlocks, explanation);
	}

	private static RuleEvaluation resultAtStart(
			boolean passed,
			List<DocumentBlock> documentBlocks,
			String explanation) {
		UUID blockId = documentBlocks.isEmpty() ? null : documentBlocks.get(0).getId();
		return new RuleEvaluation(passed, blockId, 0, 0, explanation);
	}

	private static ResponseStatusException badRequest(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}

	private record ValidatedRule(
			String name,
			String description,
			RuleType type,
			RuleSeverity severity,
			Map<String, Object> config) {
	}

	private record RuleEvaluation(
			boolean passed,
			UUID blockId,
			Integer locationStart,
			Integer locationEnd,
			String explanation) {
	}
}
