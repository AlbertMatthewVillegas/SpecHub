# SpecHub: Unimplemented Functional Requirements

Based on a code review of the `merge-gate` branch at commit `9919fb3` (12 December 2026), plus the FR-8.3 and FR-8.4 access changes made afterwards, checked against `SpecHub_Functional_Requirements.md`. The application was not run.

Of 57 functional requirements, 9 are not implemented and 1 is partially implemented.

Format: ID - Functional Requirement - Reason

## Not implemented

- **FR-1.2** - The system shall support real-time co-editing by multiple users and show each user’s cursor and presence. - Every `CollaborationService` method is empty, and there is no WebSocket or other live connection between editors. Users only see each other's work once it is saved as a version.
- **FR-7.1** - The system shall log every significant action (edit, commit, branch, merge, approval, rule change, role change, export, and sign-in) with the user, time, document, version, and result. - `AuditService.logAuditEntry()` is empty and no other service calls it. The `AuditEntry` table is defined, but nothing writes to it.
- **FR-7.2** - The system shall protect audit entries from editing or deletion, including by administrators. - `assertAuditEntryImmutable()` is empty, and nothing in the entity or repository prevents updates or deletes. There are also no entries to protect until FR-7.1 is done.
- **FR-7.3** - The system shall link each audit entry to the previous one (for example, by hash chaining) so that tampering can be detected. - `AuditEntry` has `previousHash` and `entryHash` fields, but `computeEntryHash()` and `getLatestAuditEntry()` are empty, so no hash is ever calculated.
- **FR-7.4** - The system shall provide an integrity check that verifies the audit trail and reports any broken link. - `verifyAuditTrailIntegrity()` is empty. It depends on the hash chain in FR-7.3.
- **FR-7.5** - The system shall generate a compliance report for any version showing the approver, approval time, change history with rationales, and the compliance check results at that time. - `generateComplianceReport()` is empty and there is no report screen. The change history and check results are already stored, but nothing combines them into a report.
- **FR-7.6** - The system shall export reports and audit logs as PDF and CSV. - `exportReport()` and `exportAuditLog()` are empty. The existing PDF export covers documents only, and there is no CSV export.
- **FR-8.8** - The system shall record every group, membership, and role change in the audit trail. - `auditAccessChange()` is empty, and group, membership, and role changes do not call it. It depends on FR-7.1.
- **FR-8.10** - The system shall let a user request access to a document, and let the document’s owner approve or reject the request. - `requestDocumentAccess()` and `decideAccessRequest()` are empty, the `AccessRequest` table is unused, and the client files for the request form and list are empty.

## Partially implemented

- **FR-7.7** - The system shall give auditors read-only access to history and reports. - The Auditor role can view document history without editing it. There are no reports to view (FR-7.5), and `getAuditorView()` is empty.

## Not listed despite empty placeholder methods

These requirements have empty placeholder methods in the code, but are met elsewhere:

- **FR-2.4, FR-3.1, FR-3.2, FR-3.5** - `DocumentService.getDocumentContent()` opens earlier versions. `VersionControlService.createCommit()` records the author and time and requires a rationale, and no feature edits a commit's content, author, time, or rationale. `getCommitHistory()` returns the author and rationale.
- **FR-6.7, FR-8.5** - Each service checks the user's role before committing, approving, merging, defining rules, configuring gates, or setting the approved version.
- **FR-8.4** - `setGroupRole()` and `setDocumentUserRole()` grant roles to groups and individuals. An individual has to be added to one of the document's groups before they can be given a role of their own.
- **FR-8.7** - `AccessService.getDocumentUsers()` combines the permissions of all of a user's roles, direct and through groups, and every permission check uses it.
- **FR-8.9** - The document owner is always an administrator, and the owner's role cannot be changed, so a document always has at least one.
