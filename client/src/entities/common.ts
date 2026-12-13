/**
 * SpecHub – entities extracted from the SRS (v0.0.1).
 * The SRS ERD section is empty, so entities are derived from the features
 * (FR-1.x to FR-8.x), user types (2.2) and NFRs. Items marked [inferred] are
 * not named in the SRS but are required to satisfy a stated requirement.
 */

export type UUID = string;
export type ISODateString = string;

/* ───────────── Union types ───────────── */

/** SRS 2.2 user types. */
export type Role =
  | "AUTHOR"
  | "EDITOR"
  | "REVIEWER"
  | "COMPLIANCE_OFFICER"
  | "QUALITY_MANAGER"
  | "ADMINISTRATOR"
  | "AUDITOR"; // read-only (FR-7.7)

/** Actions gated by role (FR-6.7, FR-8.5). */
export type Permission =
  | "VIEW"
  | "EDIT"
  | "COMMIT"
  | "COMMENT"
  | "APPROVE"
  | "MERGE"
  | "DEFINE_RULES"
  | "CONFIGURE_GATES"
  | "SET_APPROVED_VERSION"
  | "MANAGE_ACCESS"
  | "EXPORT_REPORTS";

export type ChangeRequestStatus = "OPEN" | "MERGED" | "REJECTED" | "WITHDRAWN"; // FR-4.6

export type ApprovalDecision = "APPROVED" | "REJECTED";

export type ConflictResolutionChoice =
  | "KEEP_THEIRS"
  | "KEEP_MINE"
  | "MANUAL_EDIT"; // FR-4.3

export type RuleType =
  | "REQUIRED_SECTION"
  | "MANDATORY_TEXT"
  | "BANNED_TEXT"
  | "FORMATTING"
  | "TERMINOLOGY"
  | "READABILITY" // FR-5.2
  | "AI_ADVISORY"; // LLM-based; never gating

export type RuleSeverity = "GATING" | "ADVISORY"; // FR-5.3

export type CheckResultStatus = "PASS" | "FAIL"; // FR-5.5

export type CheckTrigger = "COMMIT" | "CHANGE_REQUEST" | "MANUAL"; // FR-5.7

export type DiffChangeType = "ADDED" | "DELETED" | "MODIFIED" | "MOVED"; // FR-3.4

export type DocumentBlockType =
  | "HEADING"
  | "CLAUSE" // auto-numbered (FR-1.1)
  | "PARAGRAPH"
  | "TABLE";

export type ExportFormat =
  | "DOCX"
  | "PDF" // export-only
  | "MARKDOWN"
  | "CSV"; // reports/audit logs only (FR-7.6)

export type ImportFormat = "DOCX" | "MARKDOWN"; // FR-1.5

export type AccessRequestStatus = "PENDING" | "APPROVED" | "REJECTED"; // FR-8.10

export type AuditAction =
  | "SIGN_IN"
  | "EDIT"
  | "COMMIT"
  | "BRANCH_CREATE"
  | "BRANCH_RENAME"
  | "BRANCH_DELETE"
  | "TAG"
  | "RESTORE"
  | "CHANGE_REQUEST_OPEN"
  | "CHANGE_REQUEST_CLOSE"
  | "MERGE"
  | "APPROVAL"
  | "SET_APPROVED_VERSION"
  | "RULE_CHANGE"
  | "AI_CHECK"
  | "GATE_CHANGE"
  | "ROLE_CHANGE"
  | "GROUP_CHANGE"
  | "MEMBERSHIP_CHANGE"
  | "ACCESS_REQUEST"
  | "EXPORT"
  | "DOCUMENT_DELETE";
