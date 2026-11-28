const mergeGateService = {
  /** FR-6.1 (Must): Protect a branch and configure approval requirements. */
  protectBranch: (): void => undefined,
  /** FR-6.2 (Must): Ensure gating checks pass before merging or publishing. */
  assertGatingChecksPass: (): void => undefined,
  /** FR-6.3 (Must): Ensure required approvals are recorded. */
  assertRequiredApprovalsMet: (): void => undefined,
  /** FR-6.3 (Must): Get merge gate status. */
  getMergeGateStatus: (): void => undefined,
  /** FR-6.4 (Must): Approve a change request. */
  approveChangeRequest: (): void => undefined,
  /** FR-6.4 (Must): Reject an approval. */
  rejectApproval: (): void => undefined,
  /** FR-6.5 (Should): Invalidate approvals after new commits. */
  invalidateApprovals: (): void => undefined,
  /** FR-6.6 (Must): Set the merged version as the approved version. */
  setApprovedVersion: (): void => undefined,
}

export default mergeGateService
