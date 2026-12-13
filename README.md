# SpecHub

## Running and testing

1. Copy `server/.env.example` to `server/.env` and fill it in. Put `VITE_GOOGLE_CLIENT_ID` in `client/.env`. Neither file is committed.
2. Server: `cd server && ./mvnw spring-boot:run` (Java 17 and PostgreSQL 16).
3. Client: `cd client && npm install && npm run dev`.

Tests: `cd server && ./mvnw test`. Docker must be running, because the API tests start their own PostgreSQL container. They use neither the development database nor `.env`.

## API conventions

Every error has the same JSON shape, whichever layer it comes from:

```json
{
  "timestamp": "2026-12-12T05:57:25.734430Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Document title is required",
  "path": "/api/documents/create",
  "fieldErrors": [{ "field": "title", "message": "Document title is required" }]
}
```

`fieldErrors` is empty unless request fields were invalid. 503 means that Google, the mail server or the AI service cannot be reached.

Documents, change requests and compliance check runs are listed one page at a time. They take `page` (from 0) and `size` (at most 100), and answer `{ items, page, size, totalItems, totalPages }`.

## AI features

Set `GEMINI_API_KEY` in `server/.env` to turn these on; `GEMINI_MODEL` is optional. The key stays on the server.

- **AI edit** (EDIT permission): select text in the editor, then review the suggestion before it replaces the text. Only the selection and the instruction are sent to Google Gemini.
- **AI check** (DEFINE_RULES permission): in the editor, under **Check compliance**. Sends the document's text and enabled rules. Findings are advice: they are not saved and never affect merge gates.

Administrators can turn both off for a document in **Document settings > AI features**. Each use is recorded in the audit log, without the text.

## Entity reference

This document describes every JPA entity in `server/src/main/java/com/example/server/entities`.
Java `UUID` fields refer to identifiers owned by the related entity, unless otherwise stated.
The entity classes also use Lombok getters/setters and parameterless constructors.

### Identity, users, and access

| Entity | Table | Fields |
|---|---|---|
| `User` | `users` | `id: UUID`; `googleSubjectId: String`; `email: String`; `passwordHash: String`; `displayName: String`; `avatarUrl: String`; `isActive: boolean`; `createdAt: Instant`; `lastLoginAt: Instant` |
| `PasswordResetToken` | `password_reset_tokens` | `id: UUID`; `tokenHash: String`; `user: User`; `createdAt: Instant`; `expiresAt: Instant` |
| `Group` | `user_groups` | `id: UUID`; `documentId: UUID`; `name: String`; `description: String`; `createdById: UUID`; `createdAt: Instant` |
| `GroupMembership` | `group_memberships` | `id: UUID`; `groupId: UUID`; `userId: UUID`; `addedById: UUID`; `addedAt: Instant` |
| `DocumentRoleAssignment` | `document_role_assignments` | `id: UUID`; `documentId: UUID`; `role: Role`; `userId: UUID`; `groupId: UUID`; `grantedById: UUID`; `grantedAt: Instant` |
| `AccessRequest` | `access_requests` | `id: UUID`; `documentId: UUID`; `requesterId: UUID`; `requestedRole: Role`; `status: AccessRequestStatus`; `decidedById: UUID`; `decidedAt: Instant`; `createdAt: Instant` |
| `RolePermission` | `role_permissions` | Composite key `RolePermissionId(role, permission)`; `role: Role`; `permission: Permission` |

### Documents, branches, and snapshots

| Entity | Table | Fields |
|---|---|---|
| `Document` | `documents` | `id: UUID`; `title: String`; `ownerId: UUID`; `defaultBranchId: UUID`; `approvedCommitId: UUID`; `createdAt: Instant`; `updatedAt: Instant`; `aiEnabled: boolean` |
| `Branch` | `branches` | `id: UUID`; `documentId: UUID`; `name: String`; `headCommitId: UUID`; `createdById: UUID`; `createdAt: Instant`; `isDeleted: boolean` |
| `BranchProtection` | `branch_protections` | `id: UUID`; `branchId: UUID`; `requiredApprovals: int`; `requiredApproverRoles: List<Role>`; `allowedApproverGroupIds: List<UUID>`; `allowedMergerGroupIds: List<UUID>`; `requireGatingChecksPass: boolean`; `invalidateApprovalsOnNewCommit: boolean`; `updatedById: UUID`; `updatedAt: Instant` |
| `Commit` | `commits` | `id: UUID`; `documentId: UUID`; `branchId: UUID`; `parentCommitIds: List<UUID>`; `authorId: UUID`; `rationale: String`; `isRestore: boolean`; `restoredFromCommitId: UUID`; `isApproved: boolean`; `contentHash: String`; `createdAt: Instant` |
| `DocumentBlock` | `document_blocks` | `id: UUID`; `commitId: UUID`; `parentBlockId: UUID`; `type: DocumentBlockType`; `position: int`; `clauseNumber: String`; `content: Object`; `contentHash: String` |
| `DraftSnapshot` | `draft_snapshots` | `id: UUID`; `documentId: UUID`; `branchId: UUID`; `userId: UUID`; `yjsState: byte[]`; `savedAt: Instant` |
| `Tag` | `tags` | `id: UUID`; `documentId: UUID`; `commitId: UUID`; `name: String`; `createdById: UUID`; `createdAt: Instant` |
| `DiffEntry` | `diff_entries` | `id: UUID`; `fromCommitId: UUID`; `toCommitId: UUID`; `blockId: UUID`; `changeType: DiffChangeType`; `before: Object`; `after: Object`; `attributedCommitId: UUID` |

### Reviews and merging

| Entity | Table | Fields |
|---|---|---|
| `ChangeRequest` | `change_requests` | `id: UUID`; `documentId: UUID`; `sourceBranchId: UUID`; `targetBranchId: UUID`; `title: String`; `description: String`; `status: ChangeRequestStatus`; `createdById: UUID`; `mergedCommitId: UUID`; `closedById: UUID`; `closedAt: Instant`; `createdAt: Instant`; `updatedAt: Instant` |
| `Approval` | `approvals` | `id: UUID`; `changeRequestId: UUID`; `approverId: UUID`; `approverRole: Role`; `decision: ApprovalDecision`; `atCommitId: UUID`; `isInvalidated: boolean`; `comment: String`; `createdAt: Instant` |
| `MergeConflict` | `merge_conflicts` | `id: UUID`; `changeRequestId: UUID`; `blockId: UUID`; `baseContent: Object`; `sourceContent: Object`; `targetContent: Object`; `resolution: ConflictResolutionChoice`; `resolvedContent: Object`; `resolvedById: UUID`; `resolvedAt: Instant` |
| `Comment` | `comments` | `id: UUID`; `documentId: UUID`; `commitId: UUID`; `blockId: UUID`; `anchorStart: Integer`; `anchorEnd: Integer`; `parentCommentId: UUID`; `authorId: UUID`; `body: String`; `isResolved: boolean`; `resolvedById: UUID`; `createdAt: Instant` |
| `ChangeRequestComment` | `change_request_comments` | `id: UUID`; `changeRequestId: UUID`; `diffEntryId: UUID`; `blockId: UUID`; `authorId: UUID`; `body: String`; `createdAt: Instant` |

### Compliance

| Entity | Table | Fields |
|---|---|---|
| `ComplianceRule` | `compliance_rules` | `id: UUID`; `documentId: UUID`; `name: String`; `description: String`; `type: RuleType`; `severity: RuleSeverity`; `isEnabled: boolean`; `currentVersionId: UUID`; `createdById: UUID`; `createdAt: Instant` |
| `ComplianceRuleVersion` | `compliance_rule_versions` | `id: UUID`; `ruleId: UUID`; `versionNumber: int`; `config: Map<String, Object>`; `severity: RuleSeverity`; `isEnabled: boolean`; `changedById: UUID`; `changedAt: Instant` |
| `ComplianceCheckRun` | `compliance_check_runs` | `id: UUID`; `documentId: UUID`; `commitId: UUID`; `changeRequestId: UUID`; `trigger: CheckTrigger`; `triggeredById: UUID`; `passedGating: boolean`; `startedAt: Instant`; `completedAt: Instant` |
| `ComplianceCheckResult` | `compliance_check_results` | `id: UUID`; `runId: UUID`; `ruleVersionId: UUID`; `status: CheckResultStatus`; `severity: RuleSeverity`; `blockId: UUID`; `locationStart: Integer`; `locationEnd: Integer`; `explanation: String` |
| `AiCheckRecord` | `ai_check_records` | `id: UUID`; `resultId: UUID`; `model: String`; `prompt: String`; `output: String`; `confirmedById: UUID`; `confirmedAt: Instant`; `createdAt: Instant` |
| `ComplianceReport` | `compliance_reports` | `id: UUID`; `documentId: UUID`; `commitId: UUID`; `generatedById: UUID`; `approverId: UUID`; `approvedAt: Instant`; `checkRunId: UUID`; `format: ComplianceReportFormat`; `generatedAt: Instant` |

### Audit and data transfer

| Entity | Table | Fields |
|---|---|---|
| `AuditEntry` | `audit_entries` | `id: UUID`; `sequence: long`; `actorId: UUID`; `action: AuditAction`; `documentId: UUID`; `commitId: UUID`; `targetType: String`; `targetId: UUID`; `result: String`; `details: Map<String, Object>`; `occurredAt: Instant`; `previousHash: String`; `entryHash: String` |
| `AuditIntegrityCheck` | `audit_integrity_checks` | `id: UUID`; `runById: UUID`; `fromSequence: long`; `toSequence: long`; `isValid: boolean`; `firstBrokenSequence: Long`; `ranAt: Instant` |
| `ImportExportRecord` | `import_export_records` | `id: UUID`; `documentId: UUID`; `commitId: UUID`; `userId: UUID`; `direction: ImportExportDirection`; `format: FileFormat`; `isApprovedVersion: Boolean`; `createdAt: Instant` |

`audit_entries` is append-only. On startup the server adds database triggers that refuse changes and deletions, and the `audit_chain_head` table, which holds the newest entry's hash. Both are needed to check the audit trail. To clear a development database, drop and recreate it rather than deleting audit entries.

## Enumerations

All enumerations are declared in `EntityEnums`.

| Enumeration | Values |
|---|---|
| `Role` | `AUTHOR`, `EDITOR`, `REVIEWER`, `COMPLIANCE_OFFICER`, `QUALITY_MANAGER`, `ADMINISTRATOR`, `AUDITOR` |
| `Permission` | `VIEW`, `EDIT`, `COMMIT`, `COMMENT`, `APPROVE`, `MERGE`, `DEFINE_RULES`, `CONFIGURE_GATES`, `SET_APPROVED_VERSION`, `MANAGE_ACCESS`, `EXPORT_REPORTS` |
| `ChangeRequestStatus` | `OPEN`, `MERGED`, `REJECTED`, `WITHDRAWN` |
| `ApprovalDecision` | `APPROVED`, `REJECTED` |
| `ConflictResolutionChoice` | `KEEP_THEIRS`, `KEEP_MINE`, `MANUAL_EDIT` |
| `RuleType` | `REQUIRED_SECTION`, `MANDATORY_TEXT`, `BANNED_TEXT`, `FORMATTING`, `TERMINOLOGY`, `READABILITY`, `AI_ADVISORY` |
| `RuleSeverity` | `GATING`, `ADVISORY` |
| `CheckResultStatus` | `PASS`, `FAIL` |
| `CheckTrigger` | `COMMIT`, `CHANGE_REQUEST`, `MANUAL` |
| `DiffChangeType` | `ADDED`, `DELETED`, `MODIFIED`, `MOVED` |
| `DocumentBlockType` | `HEADING`, `CLAUSE`, `PARAGRAPH`, `TABLE` |
| `FileFormat` | `DOCX`, `PDF`, `MARKDOWN`, `CSV` |
| `AccessRequestStatus` | `PENDING`, `APPROVED`, `REJECTED` |
| `AuditAction` | `SIGN_IN`, `EDIT`, `COMMIT`, `BRANCH_CREATE`, `BRANCH_RENAME`, `BRANCH_DELETE`, `TAG`, `RESTORE`, `CHANGE_REQUEST_OPEN`, `CHANGE_REQUEST_CLOSE`, `MERGE`, `APPROVAL`, `SET_APPROVED_VERSION`, `RULE_CHANGE`, `AI_CHECK`, `GATE_CHANGE`, `ROLE_CHANGE`, `GROUP_CHANGE`, `MEMBERSHIP_CHANGE`, `ACCESS_REQUEST`, `EXPORT` |
| `ImportExportDirection` | `IMPORT`, `EXPORT` |
| `ComplianceReportFormat` | `PDF`, `CSV` |

Default document role permissions are seeded into `role_permissions` at startup.
Existing mappings are preserved, and missing defaults are added:

| Role | Default permissions |
|---|---|
| `AUTHOR`, `EDITOR` | `VIEW`, `EDIT`, `COMMIT`, `COMMENT` |
| `REVIEWER` | `VIEW`, `COMMENT`, `APPROVE` |
| `COMPLIANCE_OFFICER` | `VIEW`, `COMMENT`, `DEFINE_RULES`, `CONFIGURE_GATES`, `EXPORT_REPORTS` |
| `QUALITY_MANAGER` | `VIEW`, `COMMENT`, `APPROVE`, `MERGE`, `SET_APPROVED_VERSION`, `EXPORT_REPORTS` |
| `ADMINISTRATOR` | All permissions |
| `AUDITOR` | `VIEW`, `EXPORT_REPORTS` |

## Supporting key class

- `RolePermissionId` implements `Serializable` and is the composite primary key for `RolePermission`. Its fields are `role: Role` and `permission: Permission`.