# SpecHub: Unimplemented Functional Requirements

Based on a code review of the `merge-gate` branch at commit `9919fb3` (12 December 2026), plus the access changes (FR-8.3, FR-8.4, FR-8.8, FR-8.10), the audit trail and reports (FR-7.1 to FR-7.7), and real-time co-editing (FR-1.2) added afterwards, checked against `SpecHub_Functional_Requirements.md`. Only the parts added afterwards were tested in the running application.

All 57 functional requirements are implemented.

Format: ID - Functional Requirement - Reason

## Not implemented

None.

## Not listed despite empty placeholder methods

These requirements have empty placeholder methods in the code, but are met elsewhere:

- **FR-2.4, FR-3.1, FR-3.2, FR-3.5** - `DocumentService.getDocumentContent()` opens earlier versions. `VersionControlService.createCommit()` records the author and time and requires a rationale, and no feature edits a commit's content, author, time, or rationale. `getCommitHistory()` returns the author and rationale.
- **FR-6.7, FR-8.5** - Each service checks the user's role before committing, approving, merging, defining rules, configuring gates, or setting the approved version.
- **FR-8.4** - `setGroupRole()` and `setDocumentUserRole()` grant roles to groups and individuals. An individual gets a role of their own by being in one of the document's groups first, or by having an access request approved.
- **FR-8.7** - `AccessService.getDocumentUsers()` combines the permissions of all of a user's roles, direct and through groups, and every permission check uses it.
- **FR-8.9** - The document owner is always an administrator, and the owner's role cannot be changed, so a document always has at least one.
