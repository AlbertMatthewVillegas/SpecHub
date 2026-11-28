package com.example.server.services;

import org.springframework.stereotype.Service;

@Service
public class AccessService {
	/** FR-6.7 (Must): Authorize an action by user role. */
	public void authorizeAction() {
	}

	/** FR-6.7 (Must): Require a permission for an action. */
	public void requirePermission() {
	}

	/** FR-8.1 (Must): Create a user group. */
	public void createGroup() {
	}

	/** FR-8.1 (Must): Rename a user group. */
	public void renameGroup() {
	}

	/** FR-8.1 (Must): Delete a user group. */
	public void deleteGroup() {
	}

	/** FR-8.2 (Must): Add a group member by Google account email. */
	public void addGroupMemberByEmail() {
	}

	/** FR-8.2 (Must): Remove a group member. */
	public void removeGroupMember() {
	}

	/** FR-8.3 (Must): Ensure the user has access to a document. */
	public void assertDocumentAccess() {
	}

	/** FR-8.4 (Must): Grant a role on a document. */
	public void grantDocumentRole() {
	}

	/** FR-8.4 (Must): Revoke a document role. */
	public void revokeDocumentRole() {
	}

	/** FR-8.5 (Must): Check whether an action is permitted. */
	public void canPerformAction() {
	}

	/** FR-8.6 (Must): Set branch approver and merger groups. */
	public void setBranchApproverGroups() {
	}

	/** FR-8.7 (Should): Resolve permissions across a user's groups. */
	public void resolveCombinedPermissions() {
	}

	/** FR-8.8 (Must): Audit an access change. */
	public void auditAccessChange() {
	}

	/** FR-8.9 (Should): Ensure the last administrator cannot be removed or demoted. */
	public void assertNotLastAdministrator() {
	}

	/** FR-8.10 (Could): Request document access. */
	public void requestDocumentAccess() {
	}

	/** FR-8.10 (Could): Approve or reject an access request. */
	public void decideAccessRequest() {
	}

	/** FR-8.11 (Must): Get a user's effective permissions on a document. */
	public void getEffectivePermissions() {
	}
}
