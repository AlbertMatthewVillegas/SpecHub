package com.example.server.services;

import java.time.Instant;
import java.util.UUID;

import com.example.server.change_requests.dto.ChangeRequestResponse;
import com.example.server.change_requests.dto.CreateChangeRequestRequest;
import com.example.server.entities.Branch;
import com.example.server.entities.ChangeRequest;
import com.example.server.repositories.BranchRepository;
import com.example.server.repositories.ChangeRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static com.example.server.entities.EntityEnums.ChangeRequestStatus;

@Service
public class ChangeRequestService {
	private static final int MAX_TITLE_LENGTH = 160;
	private static final int MAX_DESCRIPTION_LENGTH = 1000;

	private final BranchRepository branches;
	private final ChangeRequestRepository changeRequests;
	private final AccessService accessService;
	private final ComplianceService complianceService;

	public ChangeRequestService(
			BranchRepository branches,
			ChangeRequestRepository changeRequests,
			AccessService accessService,
			ComplianceService complianceService) {
		this.branches = branches;
		this.changeRequests = changeRequests;
		this.accessService = accessService;
		this.complianceService = complianceService;
	}

	/** FR-4.1 (Must): Create a change request from a branch. */
	@Transactional
	public ChangeRequestResponse createChangeRequest(UUID actorId, CreateChangeRequestRequest request) {
		if (actorId == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
		}
		if (request == null || request.sourceBranchId() == null || request.targetBranchId() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and target branches are required");
		}
		String title = request.title() == null ? "" : request.title().trim();
		String description = request.description() == null ? "" : request.description().trim();
		if (title.isBlank() || title.length() > MAX_TITLE_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Change request title is required and must be no more than " + MAX_TITLE_LENGTH + " characters");
		}
		if (description.length() > MAX_DESCRIPTION_LENGTH) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Change request description must be no more than " + MAX_DESCRIPTION_LENGTH + " characters");
		}

		Branch source = findActiveBranch(request.sourceBranchId());
		Branch target = findActiveBranch(request.targetBranchId());
		if (!source.getDocumentId().equals(target.getDocumentId())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Both branches must belong to the same document");
		}
		if (source.getId().equals(target.getId())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Source and target branches must be different");
		}
		accessService.requireDocumentAccess(actorId, source.getDocumentId());

		Instant now = Instant.now();
		ChangeRequest changeRequest = new ChangeRequest();
		changeRequest.setId(UUID.randomUUID());
		changeRequest.setDocumentId(source.getDocumentId());
		changeRequest.setSourceBranchId(source.getId());
		changeRequest.setTargetBranchId(target.getId());
		changeRequest.setTitle(title);
		changeRequest.setDescription(description);
		changeRequest.setStatus(ChangeRequestStatus.OPEN);
		changeRequest.setCreatedById(actorId);
		changeRequest.setCreatedAt(now);
		changeRequest.setUpdatedAt(now);
		ChangeRequest saved = changeRequests.save(changeRequest);
		complianceService.runChecksOnChangeRequest(actorId, saved.getId());
		return ChangeRequestResponse.from(saved);
	}

	private Branch findActiveBranch(UUID branchId) {
		return branches.findById(branchId)
				.filter(branch -> !branch.isDeleted())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active branch not found"));
	}

	/** FR-4.2 (Must): Detect conflicts before merging. */
	public void detectConflicts() {
	}

	/** FR-4.3 (Must): Get the conflict view. */
	public void getConflictView() {
	}

	/** FR-4.3 (Must): Resolve a merge conflict. */
	public void resolveConflict() {
	}

	/** FR-4.4 (Must): Merge a change request without overwriting unresolved content. */
	public void mergeChangeRequest() {
	}

	/** FR-4.4 (Must): Ensure no unresolved conflicts remain. */
	public void assertNoUnresolvedConflicts() {
	}

	/** FR-4.5 (Should): Comment on a change request or change. */
	public void commentOnChangeRequest() {
	}

	/** FR-4.6 (Must): Reject a change request. */
	public void rejectChangeRequest() {
	}

	/** FR-4.6 (Must): Withdraw a change request. */
	public void withdrawChangeRequest() {
	}

	/** FR-4.6 (Must): Record a change request outcome. */
	public void recordChangeRequestOutcome() {
	}
}
