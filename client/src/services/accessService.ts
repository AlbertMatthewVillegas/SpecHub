const accessService = {
  /** FR-6.7 (Must): Authorize an action by user role. */
  authorizeAction: (): void => undefined,
  /** FR-6.7 (Must): Require a permission for an action. */
  requirePermission: (): void => undefined,
  /** FR-8.1 (Must): Create a user group. */
  createGroup: (): void => undefined,
  /** FR-8.1 (Must): Rename a user group. */
  renameGroup: (): void => undefined,
  /** FR-8.1 (Must): Delete a user group. */
  deleteGroup: (): void => undefined,
  /** FR-8.2 (Must): Add a group member by Google account email. */
  addGroupMemberByEmail: (): void => undefined,
  /** FR-8.2 (Must): Remove a group member. */
  removeGroupMember: (): void => undefined,
  /** FR-8.3 (Must): Ensure the user has access to a document. */
  assertDocumentAccess: (): void => undefined,
  /** FR-8.4 (Must): Grant a role on a document. */
  grantDocumentRole: (): void => undefined,
  /** FR-8.4 (Must): Revoke a document role. */
  revokeDocumentRole: (): void => undefined,
  /** FR-8.5 (Must): Check whether an action is permitted. */
  canPerformAction: (): void => undefined,
  /** FR-8.6 (Must): Set branch approver and merger groups. */
  setBranchApproverGroups: (): void => undefined,
  /** FR-8.7 (Should): Resolve permissions across a user's groups. */
  resolveCombinedPermissions: (): void => undefined,
  /** FR-8.8 (Must): Audit an access change. */
  auditAccessChange: (): void => undefined,
  /** FR-8.9 (Should): Ensure the last administrator cannot be removed or demoted. */
  assertNotLastAdministrator: (): void => undefined,
  /** FR-8.10 (Could): Request document access. */
  requestDocumentAccess: (): void => undefined,
  /** FR-8.10 (Could): Approve or reject an access request. */
  decideAccessRequest: (): void => undefined,
  /** FR-8.11 (Must): Get a user's effective permissions on a document. */
  getEffectivePermissions: (): void => undefined,
}

export default accessService
