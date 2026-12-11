# Functional Requirements

This document maps the services in SpecHub to the functional requirements in the SRS.

## Status definitions

- **Implemented**: the server or client contains working behavior for the function.
- **Partial**: the function has behavior or an API surface, but does not complete the SRS requirement.
- **Not implemented**: the function is a stub, placeholder, or missing from both the server and client.

## AuthService

**Entities:** `User`, `PasswordResetToken`, `RevokedAccessToken`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `login(email, password)` | FR-7.1, NFR-SEC.1 | Verifies the normalized email and encoded password, loads the user, updates the last-login time, and issues a JWT. |
| Implemented | `register(name, email, password)` | NFR-SEC.1 | Validates the user details, prevents duplicate email addresses, creates an active user, and issues a JWT. |
| Implemented | `changePassword(...)` | NFR-SEC.6 | Verifies the current password, validates the new password, and updates the encoded password. |
| Implemented | `logout(token)` | NFR-SEC.1 | The dashboard calls the logout endpoint; the server stores a hash of the token until it expires, and the JWT authentication filter rejects revoked tokens. The client also clears its stored token and user. |

## GoogleAuthService

**Entities:** `User`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `authenticate(credential)` | External Google authentication, FR-7.1, NFR-SEC.1 | Verifies a Google ID credential, creates or loads the matching user, and issues an application JWT. |

## PasswordResetService

**Entities:** `User`, `PasswordResetToken`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `requestReset(email)` | Supporting authentication function | Creates a reset token and sends reset email when email delivery is available. |
| Implemented | `resetPassword(token, newPassword)` | Supporting authentication function | Validates the token and updates the user's password. |

## JwtTokenService

**Entities:** `User`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `issueToken(userId)` | NFR-SEC.1, NFR-SEC.2 | Creates a signed application access token for the user. |
| Implemented | `verifyToken(token)` | NFR-SEC.1, NFR-SEC.2 | Parses, validates, and returns the user ID from a signed token. |
| Implemented | `getTokenExpiration(token)`, `hashToken(token)` | NFR-SEC.1 | Validates the token to retrieve its expiry and creates a SHA-256 fingerprint for server-side revocation tracking. |

## DocumentService

**Entities:** `Document`, `Branch`, `Commit`, `DocumentBlock`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `createDocument(ownerId, request)` | FR-1.1 | Validates document metadata and transactionally creates the document, its default `main` branch, and initial empty commit. The authenticated API returns the created document. |
| Implemented | `getDocuments(userId)` | FR-1.1 | Lists documents owned by the authenticated user and documents available through their group memberships, newest updated first. |
| Implemented | `getDocumentContent(actorId, documentId, branchId)` | FR-1.1 | Returns a branch's head version (default branch when none is given) with its blocks, and whether it is the approved version. Requires `VIEW`. |
| Implemented | `updateDocumentBlocks(actorId, documentId, request)` | FR-1.1 | Saves the editor's blocks as a new commit through `VersionControlService.createCommit()`, so history is never edited and compliance checks run. Each block stores its text, depth and serialized editor node. Refuses with 409 when the branch has moved past `baseCommitId`. Clears the user's draft. Requires `EDIT` and `COMMIT`. |
| Implemented | `renumberClauses(actorId, documentId, request)` | FR-1.1 | Renumbers typed clause numbers ("3.2 ...") on the branch head in sequence by depth and commits the result; no commit when already in sequence. The editor's **Renumber clauses** button applies the same rule in the editor. Clauses in numbered lists are numbered by the list. |
| Implemented | `getComments()`, `addComment()` | FR-1.3 | Comment threads anchored to a block of a version, with character offsets and the commented text so the anchor can be found again after edits. Requires `COMMENT` (listing requires `VIEW`). |
| Implemented | `replyToComment()` | FR-1.3 | Replies join the thread's root comment. |
| Implemented | `resolveComment()` | FR-1.3 | Resolves or reopens a thread, recording who resolved it and when. Replies cannot be resolved on their own. |
| Implemented | `autosaveDraft()` | FR-1.4 | Keeps one `DraftSnapshot` per user and branch: the serialized editor state and the version it was edited from. The editor autosaves 1.5 s after each change, to the server and to browser storage, so work survives a lost connection. Requires `EDIT`. |
| Implemented | `recoverUnsavedDraft()`, `discardDraft()` | FR-1.4 | On opening a document, the newer of the server and local drafts is offered for restore when it differs from the saved version, with a warning if it was made on an older version. |
| Implemented | `importDocument()` | FR-1.5 | The editor converts DOCX (mammoth) or Markdown (including GitHub tables) into blocks; the server commits them as a new version and writes an `IMPORT` `ImportExportRecord`. |
| Implemented | `exportDocument()` | FR-1.6, FR-2.7 | Exports a saved version and writes an `EXPORT` `ImportExportRecord` noting whether it is the approved version. The server renders PDF (PDFBox) and Markdown; DOCX is rendered in the browser. Exports of anything but the approved version carry a warning in the response and in the file. |

## Word editor (client)

**Route:** `/documents/:documentId/editor`, opened from a document title on the home page.

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | Rich-text editing | FR-1.1, FR-1.4 | Lexical editor with headings, numbered and bulleted lists, check lists, tables (with cell merge), links, quotes, code blocks, horizontal rules, fonts, colours, alignment, and indentation. Loads the default branch's saved version, autosaves drafts, offers recovery, and saves versions with a required change description (**Save version**). Shows whether the loaded version is the approved one. |
| Implemented | Comments | FR-1.3 | **Comment** on selected text, a comments panel with open and resolved threads, replies, resolve and reopen, and **Show in document**. |
| Implemented | Import and export | FR-1.5, FR-1.6, FR-2.7 | Import DOCX or Markdown as a new version; export the saved version as Word, PDF or Markdown. See `importDocument()` and `exportDocument()` above. |
| Implemented | Check compliance | FR-5.5, FR-5.7 | Sends the current draft to `ComplianceService.checkDraft()` and shows the results in a side panel: gating pass/fail summary, failures first, flagged text with context, and **Show in document**, which selects and highlights the failing text. The panel warns when the document has changed since the check. |

## CollaborationService

**Entities:** `Document`, `DraftSnapshot`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Not implemented | `joinCoEditingSession()` | FR-1.2 | Empty server placeholder; no real-time session implementation. |
| Not implemented | `leaveCoEditingSession()` | FR-1.2 | Empty server placeholder. |
| Not implemented | `broadcastEdit()` | FR-1.2, NFR-PERF.1 | Empty server placeholder; no WebSocket or CRDT/OT synchronization is present. |
| Not implemented | `updatePresence()` | FR-1.2 | Empty server placeholder. |
| Not implemented | `getPresence()` | FR-1.2 | Empty server placeholder. |

## VersionControlService

**Entities:** `Commit`, `Branch`, `Tag`, `Document`, `DiffEntry`, `DocumentBlock`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Partial | `createCommit(actorId, request)` | FR-2.1, FR-3.1, FR-3.2 | `POST /api/version-control/commits` requires the COMMIT permission and a rationale, creates a commit on the branch head that copies the parent's blocks, and runs compliance checks on the commit and on open change requests from the branch. New content cannot be submitted yet, and there is no client UI. |
| Not implemented | `createBranch()` | FR-2.2 | Empty server and client placeholder. |
| Not implemented | `renameBranch()` | FR-2.2 | Empty server and client placeholder. |
| Not implemented | `deleteBranch()` | FR-2.2 | Empty server and client placeholder. |
| Not implemented | `createTag()` | FR-2.3 | Empty server and client placeholder. |
| Not implemented | `getCommitHistory()` | FR-2.4, FR-3.5 | Empty server and client placeholder. |
| Not implemented | `getVersion()` | FR-2.4 | Empty server and client placeholder. |
| Not implemented | `restoreVersion()` | FR-2.5 | Empty server and client placeholder. |
| Not implemented | `getApprovedVersion()` | FR-2.6 | Empty placeholder. |
| Not implemented | `assertSingleApprovedVersion()` | FR-2.6 | Empty placeholder. |
| Not implemented | `getNonApprovedWarning()` | FR-2.7 | Empty placeholder. |
| Not implemented | `validateCommitRationale()` | FR-3.1 | Empty placeholder. |
| Not implemented | `recordCommitTimestamp()` | FR-3.2 | Empty placeholder. |
| Not implemented | `assertHistoryImmutable()` | FR-3.2 | Empty placeholder. |
| Not implemented | `compareVersions()` | FR-3.3 | Empty placeholder. |
| Not implemented | `classifyChanges()` | FR-3.4 | Empty placeholder. |
| Not implemented | `getHistoryWithAttribution()` | FR-3.5 | Empty placeholder. |
| Not implemented | `filterHistory()` | FR-3.6 | Empty placeholder. |

## ChangeRequestService

**Entities:** `ChangeRequest`, `MergeConflict`, `Comment`, `ChangeRequestComment`, `DiffEntry`, `Approval`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Partial | `createChangeRequest(actorId, request)` | FR-4.1 | `POST /api/change-requests` validates the title and branches (same document, different branches), opens the change request, and runs compliance checks on the source branch head. There is no client UI. |
| Not implemented | `detectConflicts()` | FR-4.2 | Empty server and client placeholder. |
| Not implemented | `getConflictView()` | FR-4.3 | Empty server and client placeholder. |
| Not implemented | `resolveConflict()` | FR-4.3, FR-4.4 | Empty server and client placeholder. |
| Not implemented | `mergeChangeRequest()` | FR-4.4 | Empty server and client placeholder. |
| Not implemented | `assertNoUnresolvedConflicts()` | FR-4.4 | Empty placeholder. |
| Not implemented | `commentOnChangeRequest()` | FR-4.5 | Empty placeholder. |
| Not implemented | `rejectChangeRequest()` | FR-4.6 | Empty placeholder. |
| Not implemented | `withdrawChangeRequest()` | FR-4.6 | Empty placeholder. |
| Not implemented | `recordChangeRequestOutcome()` | FR-4.6 | Empty placeholder. |

## ComplianceService

**Entities:** `ComplianceRule`, `ComplianceRuleVersion`, `ComplianceCheckRun`, `ComplianceCheckResult`, `AiCheckRecord`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `getRules()`, `getRule()` | FR-5.1 | Lists or loads rules for one document; a rule from another document returns 404. |
| Implemented | `createComplianceRule()` | FR-5.1 | Document-scoped rule creation with Compliance Officer/Administrator authorization and an initial immutable version. |
| Implemented | `updateComplianceRule()` | FR-5.1 | Document-scoped rule edits create a new immutable version. |
| Implemented | `setRuleEnabled()` | FR-5.1 | Enable/disable changes are recorded as new rule versions. |
| Implemented | `evaluateRule()` | FR-5.2, FR-5.5 | Deterministic required-section, mandatory/banned-text, formatting, terminology, and readability evaluators report pass/fail and locations. |
| Implemented | `setRuleSeverity()` | FR-5.3 | Gating/advisory severity is configured through rule creation/editing and versioned. |
| Implemented | `runChecksOnCommit()` | FR-5.4 | New document and version-control commits run checks automatically; open change requests on the updated source branch are checked again. |
| Implemented | `runChecksOnChangeRequest()` | FR-5.4 | Creating a change request runs checks against its source branch head. |
| Implemented | `getCheckResults()` | FR-5.5 | Document users can view run history, result status, severity, location, and explanation. |
| Implemented | `getRuleVersionHistory()` | FR-5.6 | Version history preserves rule name, description, type, configuration, severity, enabled state, actor, and timestamp. |
| Implemented | `getRulesInForceAt()` | FR-5.6 | Returns enabled document rules as of the requested timestamp. |
| Implemented | `rerunChecks()` | FR-5.7 | Document users can rerun a prior commit/change-request check on demand. The run must belong to the requested document. |
| Implemented | `checkDraft()` | FR-5.5, FR-5.7 | `POST /api/compliance/documents/{documentId}/checks/draft` evaluates unsaved editor blocks (heading, paragraph, clause, table) against the document's enabled rules, using the same evaluators as commits. Results give the block index, character range, and explanation. Draft checks are not saved; the recorded runs remain those on commits and change requests. |

AI-assisted advisory checks and human confirmation are not implemented. Compliance rules are document-scoped; organization-wide rules are not exposed. Every compliance endpoint is nested under `/api/compliance/documents/{documentId}`, apart from `GET /api/compliance/managed-documents`.

## MergeGateService

**Entities:** `BranchProtection`, `Approval`, `ChangeRequest`, `Commit`, `Document`, `ComplianceCheckRun`, `ComplianceCheckResult`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Not implemented | `protectBranch()` | FR-6.1 | Empty server and client placeholder. |
| Not implemented | `assertGatingChecksPass()` | FR-6.2 | Empty server and client placeholder. |
| Not implemented | `assertRequiredApprovalsMet()` | FR-6.3 | Empty server and client placeholder. |
| Not implemented | `getMergeGateStatus()` | FR-6.2, FR-6.3 | Empty placeholder. |
| Not implemented | `approveChangeRequest()` | FR-6.3, FR-6.4 | Empty server and client placeholder. |
| Not implemented | `rejectApproval()` | Supporting FR-6.3 decision behavior | Empty placeholder. |
| Not implemented | `invalidateApprovals()` | FR-6.5 | Empty server and client placeholder. |
| Not implemented | `setApprovedVersion()` | FR-6.6 | Empty server and client placeholder. |

## AccessService

**Entities:** `User`, `Group`, `GroupMembership`, `DocumentRoleAssignment`, `AccessRequest`, `RolePermission`, `BranchProtection`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Not implemented | `authorizeAction()` | FR-6.7, FR-8.3, FR-8.5 | Empty server and client placeholder. |
| Not implemented | `requirePermission()` | FR-6.7, FR-8.5 | Empty server and client placeholder. |
| Implemented | `createGroup()` | FR-8.1 | Document administrators can create groups; document members can view them. |
| Implemented | `renameGroup()` | FR-8.1 | Administrator-only, document-scoped endpoint and client control. |
| Implemented | `deleteGroup()` | FR-8.1 | Administrator-only endpoint removes memberships, role assignments, and branch-protection references. |
| Implemented | `addGroupMemberByEmail()` | FR-8.2 | Administrator-only user search and add-to-group controls; members can view the member list. |
| Implemented | `removeGroupMember()` | FR-8.2 | Administrator-only removal; document members can view group membership. |
| Not implemented | `assertDocumentAccess()` | FR-8.3 | Empty placeholder. Access checks are done by `requireDocumentAccess()` below. |
| Implemented | `requireDocumentAccess()`, `requireDocumentPermission()`, `requireComplianceManager()` | FR-8.3, FR-8.5 | Used by the document, version-control, change-request, and compliance services to reject users without a role on the document or without the required permission. |
| Not implemented | `grantDocumentRole()` | FR-8.4 | Empty server and client placeholder. |
| Implemented | `setDocumentUserRole()` | FR-8.4 | Administrator-only direct role updates for document members; effective permissions are recalculated from the selected role. |
| Not implemented | `revokeDocumentRole()` | FR-8.4 | Empty placeholder. |
| Not implemented | `canPerformAction()` | FR-8.5 | Empty server and client placeholder. |
| Not implemented | `setBranchApproverGroups()` | FR-8.6 | Empty server and client placeholder. |
| Not implemented | `resolveCombinedPermissions()` | FR-8.7 | Empty server and client placeholder. |
| Not implemented | `auditAccessChange()` | FR-8.8 | Empty placeholder; audit behavior is not connected. |
| Not implemented | `assertNotLastAdministrator()` | FR-8.9 | Empty placeholder. |
| Not implemented | `requestDocumentAccess()` | FR-8.10 | Empty server and client placeholder. |
| Not implemented | `decideAccessRequest()` | FR-8.10 | Empty server and client placeholder. |
| Implemented | `getEffectivePermissions()` | FR-8.11 | Administrator-only; returns a document user's roles and effective permissions. |

## AuditService

**Entities:** `AuditEntry`, `AuditIntegrityCheck`, `ComplianceReport`, `ImportExportRecord`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Not implemented | `logAuditEntry()` | FR-7.1 | Empty server and client placeholder. |
| Not implemented | `assertAuditEntryImmutable()` | FR-7.2 | Empty placeholder. |
| Not implemented | `computeEntryHash()` | FR-7.3 | Empty placeholder. |
| Not implemented | `getLatestAuditEntry()` | FR-7.3 | Empty placeholder. |
| Not implemented | `verifyAuditTrailIntegrity()` | FR-7.4 | Empty server and client placeholder. |
| Not implemented | `generateComplianceReport()` | FR-7.5 | Empty server and client placeholder. |
| Not implemented | `exportReport()` | FR-7.6 | Empty server and client placeholder. |
| Not implemented | `exportAuditLog()` | FR-7.6 | Empty server and client placeholder. |
| Not implemented | `getAuditorView()` | FR-7.7 | Empty server and client placeholder. |

No audit hash chain or export behavior is currently implemented.

## Overall SRS coverage

| Feature | Implemented | Partial | Not implemented |
|---|---|---|---|
| 1. Structured rich-text collaborative editor | - | FR-1.1, FR-1.5, FR-1.6 (client-side editor and DOCX only; nothing is saved) | FR-1.2 to FR-1.4 |
| 2. Git-style version control | - | FR-2.1 (server API only) | FR-2.2 to FR-2.7 |
| 3. Attribution and visual diff | - | - | FR-3.1 to FR-3.6 |
| 4. Change requests and merging | - | FR-4.1 (server API only) | FR-4.2 to FR-4.6 |
| 5. Automated compliance testing | FR-5.1 to FR-5.3, FR-5.5 to FR-5.7 | FR-5.4 (runs on commits and change requests, which have no client UI yet) | - |
| 6. Merge gates and approvals | - | - | FR-6.1 to FR-6.7 |
| 7. Audit trail and reports | - | - | FR-7.1 to FR-7.7 |
| 8. Group and access management | FR-8.1, FR-8.2, FR-8.11 | FR-8.3, FR-8.4, FR-8.5 | FR-8.6 to FR-8.10 |
| Authentication and password reset | Login, registration, Google login, JWT, password reset, logout | - | - |
