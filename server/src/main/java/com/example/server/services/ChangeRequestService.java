package com.example.server.services;

import org.springframework.stereotype.Service;

@Service
public class ChangeRequestService {
	/** FR-4.1 (Must): Create a change request from a branch. */
	public void createChangeRequest() {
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
