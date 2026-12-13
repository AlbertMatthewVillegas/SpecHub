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
| Implemented | `register(name, email, password)` | NFR-SEC.1 | Validates the user details, prevents duplicate email addresses, creates an active user, and issues a JWT. If the email belongs to a Google account without a password, emails its owner a set-password link instead. |
| Implemented | `changePassword(...)` | NFR-SEC.6 | Verifies the current password (skipped when a Google account has none yet), validates the new password, and updates the encoded password. |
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
| Implemented | `getDocuments(userId)` | FR-1.1, FR-8.3 | Lists the documents the authenticated user owns or has a role on, directly or through a group, newest updated first. |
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
| Implemented | Branches | FR-2.2 | The header's branch menu shows the open branch, switches branches creates one from the version on screen, and renames or deletes branches. The open branch and version are in the URL (`?branch=…&version=…`). Unsaved changes stay as the branch's draft when switching and are put back without a prompt on return in the same tab, unless someone saved a newer version meanwhile. |
| Implemented | Tags and approved version | FR-2.3, FR-2.6, FR-2.7 | In **History**, versions can be tagged (**Tag**, × to remove) and approved (**Approve**, for users with SET_APPROVED_VERSION, on default-branch versions). The approved version carries an **Approved version** badge everywhere it appears. The header shows **Approved version**, **Not the approved version** or **No approved version yet** with the FR-2.7 warning, and **View approved** opens the approved version. Actions the user's permissions do not allow (tag, approve, restore, branch changes) are hidden. |
| Implemented | Compare versions | FR-3.3, FR-3.4, FR-3.5 | **Changes** on a version in **History** compares it with the version before it; **Compare with latest** on an earlier version compares it with the branch's latest. A full-screen view shows the two versions side by side with pickers for any two versions of the branch's history, swap, **Changes only**, and previous and next change. Added content is green, deleted red, modified amber with the changed words marked, and moved violet at both places; formatting-only and renumbering changes are labelled. Each change shows who made it, when, and the rationale. Long unchanged stretches are folded. |
| Implemented | Version history | FR-2.4, FR-3.5, FR-3.6 | **History** lists the branch's versions newest first with description, author, time, tags, and Latest, Approved and source-branch badges. A search box filters by description text, and **Filters** by author, the branch versions were made on, tag or any tagged version, and a date range (calendar days in the user's time zone), showing "N of M versions" and **Clear filters**. Choosing a version opens it read-only with a banner and **Back to latest version**; it can be exported, commented on, branched from, and restored as the latest version with a change description (**Restore this version**). |
| Implemented | Co-editing | FR-1.2 | Everyone with `EDIT` who has a branch's latest version open edits it together, including changes not yet saved as a version. The header shows who else is editing, and each person's named, coloured cursor and selection are shown in the document. Undo covers only the user's own edits. While disconnected the header shows **Reconnecting...**; editing continues and is merged on return. Users without `EDIT` see the saved version. Each user's draft is autosaved only once they have made a change themselves. |
| Implemented | Comments | FR-1.3 | **Comment** on selected text, a comments panel with open and resolved threads, replies, resolve and reopen, and **Show in document**. |
| Implemented | Import and export | FR-1.5, FR-1.6, FR-2.7 | Import DOCX or Markdown as a new version; export the saved version as Word, PDF or Markdown. See `importDocument()` and `exportDocument()` above. |
| Implemented | Check compliance | FR-5.5, FR-5.7 | Sends the current draft to `ComplianceService.checkDraft()` and shows the results in a side panel: gating pass/fail summary, failures first, flagged text with context, and **Show in document**, which selects and highlights the failing text. The panel warns when the document has changed since the check. |

## CollaborationService

**Entities:** `Document`, `DraftSnapshot`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `joinCoEditingSession(actorId, accessToken, request)` | FR-1.2 | `POST /sessions/join` checks `EDIT` and returns a single-use ticket, valid for 30 seconds, that opens the WebSocket at `/api/collaboration/socket` (browsers cannot send an access token there). There is one session per branch. |
| Implemented | `getPresence(actorId, documentId, branchId)` | FR-1.2 | `GET /presence` lists the editors open on a branch. Needs `VIEW`. Editors are also sent this list over the WebSocket whenever it changes. |
| Implemented | `checkConnections()` | FR-1.2, NFR-SEC.2 | Every 15 seconds, disconnects editors who have signed out, whose access token has expired, who have lost `EDIT`, whose branch was deleted, or who have stopped answering. |
| Implemented | `CollaborationHub` | FR-1.2, NFR-PERF.1 | Runs the sessions: relays edits (Yjs updates, which merge to the same content in any order) and cursors, and gives the shared content to editors who join. The first editor to join provides the saved version's content. Leaving is closing the WebSocket. A version saved or imported from a session becomes what its editors continue from; any other new version (a merge, a restored version) ends the session, and its editors reload with their unsaved work offered as a draft. |

Sessions are kept in the server's memory. After a restart, connected editors reconnect and carry on from their own copies. Running more than one server instance would need all editors of a branch to reach the same instance.

## VersionControlService

**Entities:** `Commit`, `Branch`, `Tag`, `Document`, `DiffEntry`, `DocumentBlock`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Partial | `createCommit(actorId, request)` | FR-2.1, FR-3.1, FR-3.2 | `POST /api/version-control/commits` requires the COMMIT permission and a rationale, creates a commit on the branch head that copies the parent's blocks, and runs compliance checks on the commit and on open change requests from the branch. New content cannot be submitted yet, and there is no client UI. |
| Implemented | `listBranches(actorId, documentId)` | FR-2.2 | `GET /api/version-control/branches?documentId=` requires VIEW and lists active branches, the default branch first, with each branch's head commit. Client: the editor's branch menu. |
| Implemented | `createBranch(actorId, request)` | FR-2.2 | `POST /api/version-control/branches` requires COMMIT. The branch starts at `fromCommitId` (default: the default branch's head) and shares its history; no commit is made. Names are 1 to 100 characters (letters, numbers, spaces, `. _ / -`, starting with a letter or number) and unique among active branches, ignoring case (409 otherwise). Client: **New branch** in the editor's branch menu, from the version on screen, optionally moving unsaved changes to the new branch. |
| Implemented | `renameBranch(actorId, request)` | FR-2.2 | `PUT /api/version-control/branches/rename` with `{branchId, name}` requires COMMIT. Same name rules as `createBranch()`; changing only the case of a name is allowed, other duplicates are refused (409). Client: the pencil on a branch in the editor's branch menu. |
| Implemented | `deleteBranch(actorId, branchId)` | FR-2.2 | `DELETE /api/version-control/branches?branchId=` requires COMMIT and marks the branch deleted; its commits stay in the history. Refused (409) for the default branch, protected branches, and branches that are the source or target of an open change request. Client: the bin on a branch in the editor's branch menu, with confirmation; deleting the open branch opens the default branch. |
| Implemented | `createTag(actorId, request)`, `listTags()`, `deleteTag()` | FR-2.3 | `POST /api/version-control/tags` with `{documentId, commitId, name}`, `GET /tags?documentId=`, `DELETE /tags?tagId=`. Listing needs VIEW; adding and removing need COMMIT or SET_APPROVED_VERSION. Names are 1 to 100 characters without control characters, unique in the document ignoring case (409). Tags are returned with each commit in `getCommitHistory()`. Client: **Tag** on a version in **History**, and the × on a tag. |
| Implemented | `getCommitHistory(actorId, documentId, branchId, limit)` | FR-2.4, FR-3.5 | `GET /api/version-control/commits/history?documentId=&branchId=&limit=` requires VIEW and returns every commit reachable from the branch head through its parents, newest first, with author name, rationale, the branch each was made on, and whether it is the approved version or the branch head. `limit` is 1 to 500 (default 100), with `hasMore`. Client: the editor's **History** panel. |
| Implemented | `getVersion()` | FR-2.4 | Served by `DocumentService.getDocumentContent` with `commitId`: `GET /api/documents/{documentId}/content?branchId=&commitId=` returns that commit's blocks alongside the branch head. Client: choosing a version in **History** opens it read-only. |
| Implemented | `restoreVersion(actorId, request)` | FR-2.5, FR-3.1 | `POST /api/version-control/versions/restore` with `{branchId, commitId, baseCommitId, rationale}` requires COMMIT. Creates a new commit on the branch with a copy of the earlier version's blocks, marked `isRestore` with `restoredFromCommitId`; no history is removed, and compliance checks run as for any commit. Refused if the branch has moved past `baseCommitId` (409), if the version is already the branch head, or without a rationale (400). Client: **Restore this version** on an earlier version opened from **History**. |
| Implemented | `getApprovedVersion(actorId, documentId)` | FR-2.6 | `GET /api/version-control/versions/approved?documentId=` requires VIEW and returns the approved commit with its rationale and author, and who approved it and when (`Document.approvedById`, `approvedAt`). All commit fields are null when none is approved. |
| Implemented | `setApprovedVersion(actorId, request)` | FR-2.6, FR-8.5 | `PUT /api/version-control/versions/approved` with `{documentId, commitId, expectedApprovedCommitId}` requires SET_APPROVED_VERSION. `Document.approvedCommitId` holds the single approved version, so setting one replaces the previous one; commits' `isApproved` flags are kept in step. Only versions in the default branch's history can be approved (400). Refused if another version was approved since `expectedApprovedCommitId` (409). Client: **Approve** on a version in **History**. If the default branch is protected, its merge gates must be met (423). |
| Implemented | `assertSingleApprovedVersion(actorId, documentId)` | FR-2.6 | `POST /api/version-control/versions/approved/assert?documentId=` requires VIEW and reports whether the commits marked approved are exactly the document's approved version. |
| Implemented | `getNonApprovedWarning(actorId, documentId, commitId)` | FR-2.7 | `GET /api/version-control/versions/non-approved-warning?documentId=&commitId=` returns the warning for a version, or null for the approved version. The same text is returned with editor content (`warning`) and embedded in exports. |
| Not implemented | `validateCommitRationale()` | FR-3.1 | Empty placeholder. |
| Not implemented | `recordCommitTimestamp()` | FR-3.2 | Empty placeholder. |
| Not implemented | `assertHistoryImmutable()` | FR-3.2 | Empty placeholder. |
| Implemented | `compareVersions(actorId, documentId, fromCommitId, toCommitId, changesOnly)` | FR-3.3, FR-3.4, FR-3.5 | `GET /api/version-control/versions/compare?documentId=&fromCommitId=&toCommitId=&changesOnly=` requires VIEW. Compares any two versions of the document block by block (paragraph and clause level, `versioncontrol/diff/VersionDiff`): identical blocks in order are unchanged (longest common subsequence, patience diff for very large documents), identical blocks elsewhere are moved, similar blocks between the same unchanged neighbours are modified with a word-level diff (or flagged as formatting or numbering only), and the rest is added or deleted. Each change carries the commit that made it, with author and rationale, found along the newer version's history back to the shared history (up to 100 commits); moves and changes from the older version's side are not attributed (`fromIsAncestor`). Computed on request; `DiffEntry` is not used. Client: the comparison view. |
| Implemented | `classifyChanges()` | FR-3.4 | `GET /api/version-control/changes/classify?documentId=&fromCommitId=&toCommitId=`: `compareVersions()` with only the changed blocks. |
| Not implemented | `getHistoryWithAttribution()` | FR-3.5 | Placeholder. Covered by `getCommitHistory()` (author and rationale per commit) and `compareVersions()` (author and rationale per change). |
| Implemented | `filterHistory()` | FR-3.6 | `GET /api/version-control/history/filter` (and `/commits/history`) accept `authorId`, `since` and `until` (ISO date-times, inclusive), `madeOnBranchId` (commits made on that branch rather than inherited), `tag` (tag name, ignoring case), `taggedOnly`, and `query` (text in the rationale, up to 200 characters). All set filters must match; `since` after `until` is refused (400). The response adds `matchingCount`, `totalCount` and facets: the authors, branches and tags of the whole history with counts. Client: search and **Filters** in **History**. |

## ChangeRequestService

**Entities:** `ChangeRequest`, `MergeConflict`, `Comment`, `ChangeRequestComment`, `DiffEntry`, `Approval`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `createChangeRequest(actorId, request)` | FR-4.1 | Needs COMMENT. `POST /api/change-requests` checks the title (up to 160 characters), the description (up to 1000), and that the branches are in the same document and are different. Refused (409) if an open change request already proposes the branch to the same target, or if the target already has every change from the branch. Runs compliance checks on the source branch head. Also: `GET /api/change-requests?documentId=&status=` (the list, needs VIEW) and `GET /api/change-requests/{id}` (the detail with merge status, comments, latest compliance run and the user's permissions). Client: **Propose changes** in the editor on a branch other than the default; the change-request button in the editor header opens `/documents/:documentId/change-requests`, filtered by status. |
| Implemented | `detectConflicts(actorId, changeRequestId)` | FR-4.2 | `POST /api/change-requests/{id}/conflicts/detect` runs a block-level three-way merge (`change_requests/merge/ThreeWayMerge`) of the source and target heads against their newest common ancestor. Blocks are matched by content. A part changed on one side takes that side; the same change on both sides is taken once; different changes to the same part are a conflict. The state is UP_TO_DATE, CLEAN or CONFLICTS. Conflicts are stored per head pair. A resolution carries over to a later check if the same conflict is still there (same base, source and target content), so new commits elsewhere on a branch keep it. Client: **Check again** on the **Conflicts** tab; opening a change request also checks. |
| Implemented | `getConflictView(actorId, changeRequestId)` | FR-4.3 | `GET /api/change-requests/{id}/conflicts` returns each conflict with base, source ("mine") and target ("theirs") blocks (type, clause number, text, depth), its resolution, who resolved it and the blocks the merge will use. Client: the **Conflicts** tab shows theirs and mine side by side, with **Before either change** expandable. |
| Implemented | `resolveConflict(actorId, changeRequestId, conflictId, request)` | FR-4.3, FR-4.4 | `POST /api/change-requests/{id}/conflicts/{conflictId}/resolve` needs EDIT or MERGE and an open request. KEEP_THEIRS, KEEP_MINE, or MANUAL_EDIT with blocks, checked like editor content. The request carries the branch heads the user saw; if either branch has moved, it is refused (409). Client: **Keep theirs**, **Keep mine**, and **Edit manually** (blocks with type and text, saved as plain text). |
| Implemented | `mergeChangeRequest(actorId, changeRequestId, request)` | FR-4.4 | `POST /api/change-requests/{id}/merge` needs MERGE and an open request, with the reviewed heads (409 if either moved). Refused while any conflict is unresolved (409), and while the gates of a protected target are not met (423). Saves one merge commit on the target, with the target head and source head as parents, built from the merged blocks and resolutions. It runs compliance checks like any commit. The rationale defaults to "Merge change request: {title}". If the target already has every change, the request is marked merged without a new commit. Client: **Merge**, disabled with the reason until merging is possible, asks for the change description. After a merge into the default branch, users with SET_APPROVED_VERSION are offered **Make this the approved version**. |
| Implemented | `assertNoUnresolvedConflicts(actorId, changeRequestId)` | FR-4.4 | `POST /api/change-requests/{id}/conflicts/assert-resolved` checks again and returns 409 if any conflict is unresolved. The merge makes the same check itself. |
| Implemented | `commentOnChangeRequest(actorId, changeRequestId, request)` | FR-4.5 | `POST /api/change-requests/{id}/comments` needs COMMENT; the body is 1 to 4000 characters. To comment on one change, give `blockId` and `commitId`: the block must be in that version and the version in the document. The changed text is kept as `anchorText`. Client: **Comment on this change** beside each change on the **Changes** tab (the branch compared with where it started, with who made each change); every comment is listed on the **Discussion** tab, which also takes general comments. |
| Implemented | `rejectChangeRequest(actorId, changeRequestId, request)` | FR-4.6 | `POST /api/change-requests/{id}/reject` needs APPROVE or MERGE, with an optional reason (up to 1000 characters). 409 if already closed. Client: **Reject**. |
| Implemented | `withdrawChangeRequest(actorId, changeRequestId, request)` | FR-4.6 | `POST /api/change-requests/{id}/withdraw`: the author (with document access) or someone with MERGE. Optional reason. Client: **Withdraw**, shown to the author. |
| Implemented | `recordChangeRequestOutcome()` | FR-4.6 | Merging, rejecting and withdrawing all record the outcome once through `close()`: the status, who closed it, when, and the reason or merge description. Also recorded: the merge commit, and the branch heads and merge base at closing, so a closed request still shows what it proposed after its branch is deleted. Client: the outcome banner on a closed change request. The old `/outcome` endpoint was removed; there is no separate client call. |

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
| Implemented | `rerunChecks()` | FR-5.7 | Document users with the COMMENT permission (every role except Auditor) can rerun a prior commit/change-request check on demand. The run must belong to the requested document. |
| Implemented | `checkDraft()` | FR-5.5, FR-5.7 | `POST /api/compliance/documents/{documentId}/checks/draft` evaluates unsaved editor blocks (heading, paragraph, clause, table) against the document's enabled rules, using the same evaluators as commits. Results give the block index, character range, and explanation. Draft checks are not saved; the recorded runs remain those on commits and change requests. |

`AiService` adds AI-assisted editing and an on-demand AI compliance check under `/api/documents/{documentId}/ai` (NFR-SEC.7). Its findings are advice on the current draft and are not saved; the `AI_ADVISORY` rule type and human confirmation of AI results are not implemented. Compliance rules are document-scoped; organization-wide rules are not exposed. Every compliance endpoint is nested under `/api/compliance/documents/{documentId}`, apart from `GET /api/compliance/managed-documents`.

## MergeGateService

**Entities:** `BranchProtection`, `Approval`, `ChangeRequest`, `Commit`, `Document`, `ComplianceCheckRun`, `ComplianceCheckResult`

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `protectBranch(actorId, request)`, `unprotectBranch()`, `getBranchProtections()` | FR-6.1 | `PUT /api/merge-gates/branch-protection` with `{branchId, requiredApprovals, requiredApproverRoles, requireGatingChecksPass, invalidateApprovalsOnNewCommit}` needs CONFIGURE_GATES. 0 to 10 approvals, with at least one from each required role; only roles with APPROVE can be required (400 otherwise). `DELETE ?branchId=` removes the protection; `GET ?documentId=` (VIEW) lists the branches with their protection. A protected branch refuses direct saves, imports, renumbering and restores (423); it changes only by merging. Client: **Document settings > Merge gates**. |
| Implemented | `assertGatingChecksPass(actorId, changeRequestId)` | FR-6.2 | `POST /api/merge-gates/checks/assert-passing?changeRequestId=` returns 423 unless the latest run on the version passes every gating rule. A run that did not use exactly the rules now in force is OUTDATED and blocks until run again. `mergeChangeRequest()` and `VersionControlService.setApprovedVersion()` enforce the same gate (`MergeGateEvaluator`). Client: **Run checks again** when outdated. |
| Implemented | `assertRequiredApprovalsMet(actorId, changeRequestId)` | FR-6.3 | `POST /api/merge-gates/approvals/assert-required?changeRequestId=` returns 423 until the approvals and roles are covered and no reviewer is requesting changes. Each approver's latest decision counts once, in one role. Enforced when merging and publishing, as above: on a protected default branch, only a version merged from an approved change request can become the approved version. |
| Implemented | `getMergeGateStatus(actorId, changeRequestId)` | FR-6.2, FR-6.3 | `GET /api/merge-gates?changeRequestId=` (VIEW) returns the checks with their failures, the decisions, what is still missing, and what the user may do. Client: **Review and merge gates** on the change request, and each open change request in **Document settings > Merge gates**. |
| Implemented | `approveChangeRequest(actorId, request)` | FR-6.3, FR-6.4 | `POST /api/merge-gates/approvals` with `{changeRequestId, sourceHeadCommitId, comment}` needs APPROVE and an open request. Its author is refused (403); refused if the branch moved since it was reviewed (409). Client: **Approve**. |
| Implemented | `rejectApproval(actorId, request)` | Supporting FR-6.3 decision behavior | `POST /api/merge-gates/approvals/reject`, as approving, with a required comment (up to 255 characters). The request stays open, but merging into a protected branch is blocked until that reviewer approves or the decision is invalidated. Client: **Request changes**. |
| Implemented | `invalidateApprovals(actorId, changeRequestId)` | FR-6.5 | New commits on the source branch invalidate decisions where the target's protection asks for it (the default); they stay on record. `POST /api/merge-gates/approvals/invalidate?changeRequestId=` clears them by hand and needs CONFIGURE_GATES. Client: **Clear reviews**. |
| Implemented | `setApprovedVersion(actorId, request)` | FR-6.6 | `PUT /api/merge-gates/approved-version` with `{changeRequestId, expectedApprovedCommitId}` makes the merged version the approved version through `VersionControlService.setApprovedVersion()`. Needs SET_APPROVED_VERSION, a merge into the default branch, and its gates to be met. Client: **Make this the approved version**. |

Groups chosen for a branch with `AccessService.setBranchApproverGroups()` (FR-8.6) also limit who may approve and merge. Removing the protection of such a branch needs an administrator.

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
| Implemented | `requireDocumentAccess()`, `requireDocumentPermission()`, `requireComplianceManager()` | FR-8.3, FR-8.5 | Used by the document, version-control, change-request, and compliance services to reject users without a role on the document or without the required permission. Being in a group of the document gives no access unless the user or the group has a role. |
| Implemented | `setGroupRole(actorId, documentId, groupId, request)` | FR-8.4 | Administrators only (403 otherwise). `PUT /api/access/documents/{documentId}/groups/{groupId}/role` with `{role}` sets the role a group gives its members, replacing any previous one; null removes it. Groups are returned with their `role`. Client: **Group role** on a group in **Document settings**. Replaces the `grantDocumentRole()` and `revokeDocumentRole()` placeholders. |
| Implemented | `setDocumentUserRole()` | FR-8.4 | Administrator-only direct role updates for document members; effective permissions are recalculated from the selected role. |
| Not implemented | `canPerformAction()` | FR-8.5 | Empty server and client placeholder. |
| Implemented | `setBranchApproverGroups(actorId, request)` | FR-8.6 | Administrators only (403 otherwise). `PUT /api/access/branch-approver-groups` with `{branchId, approverGroupIds, mergerGroupIds}` on a protected branch (409 if it is not). An empty list allows any group; groups must belong to the document (400). Members still need a role with APPROVE or MERGE. Enforced when approving and merging (403); approvals on open requests from outside the chosen groups stop counting. If every chosen group is deleted, nobody may approve or merge until an administrator chooses again. Client: **Groups** on a branch in **Document settings > Merge gates**. |
| Not implemented | `resolveCombinedPermissions()` | FR-8.7 | Empty placeholder. `getDocumentUsers()` combines the permissions of a user's direct role and group roles, and every permission check uses it. |
| Implemented | `auditAccessChange()` | FR-8.8 | Private to the service, and called by every group, membership, role, and approver-group change. The entry is written in the same transaction as the change, so neither is saved without the other. |
| Not implemented | `assertNotLastAdministrator()` | FR-8.9 | Empty placeholder. |
| Implemented | `getOwnAccess(actorId, documentId)` | FR-8.10 | `GET /api/access/documents/{documentId}/requests/own` returns `{hasAccess, request}`: whether the user can open the document, and their newest request. It does not reveal the title. |
| Implemented | `requestDocumentAccess(actorId, documentId, request)` | FR-8.10 | `POST /api/access/documents/{documentId}/requests` with `{role}`. Refused (409) if the user already has access or a request is waiting; a user can ask again after a rejection. Client: **Request access**, shown to someone without access who opens the document or its settings. |
| Implemented | `getAccessRequests(actorId, documentId)` | FR-8.10 | Owner only (403 otherwise). `GET /api/access/documents/{documentId}/requests` lists requests, waiting ones first. |
| Implemented | `decideAccessRequest(actorId, documentId, requestId, request)` | FR-8.10 | Owner only (403 otherwise). `PUT /api/access/documents/{documentId}/requests/{requestId}/decision` with `{decision}`, `APPROVED` or `REJECTED`. Approving gives the user the role they asked for. Refused (409) if already decided, or if the user has been given a direct role since. Client: **Access requests** in **Document settings > Access**. |
| Implemented | `removeDocumentUserRole(actorId, documentId, targetUserId)` | FR-8.4 | Administrators only. `DELETE /api/access/documents/{documentId}/users/{targetUserId}/role` removes a user's direct role; roles through groups remain. Client: **Direct roles** in **Document settings > Access**, which also changes these roles. |
| Implemented | `getEffectivePermissions()` | FR-8.11 | Administrator-only; returns a document user's roles and effective permissions. |

## AuditService

**Entities:** `AuditEntry`, `AuditIntegrityCheck`, `ComplianceReport`

Every method here needs the `EXPORT_REPORTS` permission on the document (403 otherwise). Endpoints start with `/api/audit/documents/{documentId}`. No endpoint writes, changes, or deletes audit entries.

| Status | Function | SRS alignment | Evidence |
|---|---|---|---|
| Implemented | `AuditLog.record()`, `AuditLog.recordNow()` | FR-7.1 | Used by the other services. `record()` writes the entry in the transaction of the action it describes. Each entry has the user, time, document, version, action, result, and a description. Autosaving records one `EDIT` when a draft is started. Actions refused for lack of permission are recorded as `DENIED`, and those stopped by a conflict or merge gate as `FAILED`. Sign-ins, including failed ones to existing accounts, are recorded without a document, so no document's log shows them. |
| Implemented | Append-only entries | FR-7.2 | `AuditEntry` has no setters and refuses updates and removal, its repository only reads, and PostgreSQL triggers (`AuditSchemaInitializer`) refuse `UPDATE`, `DELETE`, and `TRUNCATE`. Someone who can drop the triggers can still change the table; the integrity check is there to find that. |
| Implemented | Hash chain in `AuditLog` | FR-7.3 | Each entry's SHA-256 hash covers its content and the previous entry's hash. One chain covers all documents. Its newest entry is also kept in `audit_chain_head`, so removing the latest entries is detected too. |
| Implemented | `verifyAuditTrailIntegrity(actorId, documentId)` | FR-7.4 | `POST /integrity` checks the whole chain and returns `{isValid, entryCount, fromSequence, toSequence, brokenLinks, ranAt}`. Each run is stored as an `AuditIntegrityCheck`. Client: **Check integrity** in **Document settings > Audit log**. |
| Implemented | `generateComplianceReport(actorId, documentId, commitId)` | FR-7.5 | `GET /versions/{commitId}/report` returns who approved the version and when, change-request reviews, the change history with rationales, and the check results at the time of approval (the latest results if it was never approved). Client: **Document settings > Reports**. Approvals replaced by a newer one before the audit trail existed were not stored, so they show as no recorded approval. |
| Implemented | `exportReport(actorId, documentId, commitId, format)` | FR-7.6 | `POST /versions/{commitId}/report/export?format=` returns a PDF or CSV file and stores a `ComplianceReport`. |
| Implemented | `getAuditLog(actorId, documentId, filter, limit)` | FR-7.1, FR-7.7 | `GET /entries` returns the document's entries, newest first, a page at a time. Filters: action, user, and time range. |
| Implemented | `exportAuditLog(actorId, documentId, filter, format)` | FR-7.6 | `POST /entries/export?format=` returns every entry that matches the filters as PDF or CSV. The CSV includes the hashes. Exports are themselves logged. |
| Implemented | `getAuditorView(actorId, documentId)` | FR-7.7 | `GET` on the base path returns the document's versions and the users in its log. The Auditor role has only `VIEW` and `EXPORT_REPORTS`: opening change requests and rerunning checks need `COMMENT`, which every other role has. |

## Overall SRS coverage

| Feature | Implemented | Partial | Not implemented |
|---|---|---|---|
| 1. Structured rich-text collaborative editor | FR-1.1 to FR-1.6 | - | - |
| 2. Git-style version control | FR-2.1 to FR-2.7 | - | - |
| 3. Attribution and visual diff | FR-3.3 to FR-3.6 | FR-3.1, FR-3.2 (enforced in `createCommit`; the placeholder checks are not implemented) | - |
| 4. Change requests and merging | FR-4.1 to FR-4.6 | - | - |
| 5. Automated compliance testing | FR-5.1 to FR-5.7 | - | - |
| 6. Merge gates and approvals | FR-6.1 to FR-6.6 | FR-6.7 (each service checks role permissions; the `authorizeAction()` and `requirePermission()` placeholders are not implemented) | - |
| 7. Audit trail and reports | FR-7.1 to FR-7.7 | - | - |
| 8. Group and access management | FR-8.1 to FR-8.4, FR-8.6 to FR-8.8, FR-8.10, FR-8.11 | FR-8.5 (each service checks role permissions; the `canPerformAction()` placeholder is not implemented), FR-8.9 (the owner always stays an administrator; the `assertNotLastAdministrator()` placeholder is not implemented) | - |
| Authentication and password reset | Login, registration, Google login, JWT, password reset, logout | - | - |
