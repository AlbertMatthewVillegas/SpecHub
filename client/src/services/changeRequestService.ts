const changeRequestService = {
  /** FR-4.1 (Must): Create a change request from a branch. */
  createChangeRequest: (): void => undefined,
  /** FR-4.2 (Must): Detect conflicts before merging. */
  detectConflicts: (): void => undefined,
  /** FR-4.3 (Must): Get the conflict view. */
  getConflictView: (): void => undefined,
  /** FR-4.3 (Must): Resolve a merge conflict. */
  resolveConflict: (): void => undefined,
  /** FR-4.4 (Must): Merge a change request without overwriting unresolved content. */
  mergeChangeRequest: (): void => undefined,
  /** FR-4.4 (Must): Ensure no unresolved conflicts remain. */
  assertNoUnresolvedConflicts: (): void => undefined,
  /** FR-4.5 (Should): Comment on a change request or change. */
  commentOnChangeRequest: (): void => undefined,
  /** FR-4.6 (Must): Reject a change request. */
  rejectChangeRequest: (): void => undefined,
  /** FR-4.6 (Must): Withdraw a change request. */
  withdrawChangeRequest: (): void => undefined,
  /** FR-4.6 (Must): Record a change request outcome. */
  recordChangeRequestOutcome: (): void => undefined,
}

export default changeRequestService
