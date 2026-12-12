import type {
  ApprovalDecision, AuditAction, CheckResultStatus, ISODateString, Role, RuleSeverity, UUID,
} from "./common";

/* ───────────── Audit & reports (Feature 7) ───────────── */

export type ReportFormat = "PDF" | "CSV";

/** DENIED: the user was not allowed to; FAILED: something such as a merge gate stopped it. */
export type AuditResult = "SUCCESS" | "DENIED" | "FAILED";

/** Append-only, hash-chained (FR-7.2 / 7.3). */
export interface AuditEntry {
  id: UUID;
  sequence: number;
  actorId: UUID | null;
  actorName: string;
  actorEmail: string | null;
  action: AuditAction;
  commitId: UUID | null;
  versionRationale: string | null;
  result: AuditResult;
  summary: string;
  occurredAt: ISODateString;
  previousHash: string | null;
  entryHash: string;
}

export interface AuditLogPage {
  entries: AuditEntry[];
  nextBefore: number | null; // pass as `before` for older entries
}

export interface AuditFilter {
  action?: AuditAction;
  actorId?: UUID;
  since?: ISODateString;
  until?: ISODateString;
}

/** FR-7.7 */
export interface AuditorView {
  documentId: UUID;
  documentTitle: string;
  entryCount: number;
  actors: { id: UUID; name: string }[];
  versions: {
    commitId: UUID;
    branchName: string | null;
    rationale: string;
    authorName: string;
    createdAt: ISODateString;
    isApproved: boolean;
  }[];
}

/** FR-7.4 */
export interface AuditIntegrityCheck {
  isValid: boolean;
  entryCount: number;
  fromSequence: number;
  toSequence: number;
  brokenLinks: { sequence: number; description: string }[];
  ranAt: ISODateString;
}

export interface ReportVersion {
  commitId: UUID;
  branchName: string | null;
  authorName: string;
  createdAt: ISODateString;
  rationale: string;
  isRestore: boolean;
}

/** FR-7.5 */
export interface ComplianceReport {
  documentId: UUID;
  documentTitle: string;
  version: ReportVersion;
  approval: { approverId: UUID | null; approverName: string; approvedAt: ISODateString | null; isCurrent: boolean } | null;
  reviews: {
    changeRequestTitle: string;
    reviewerName: string;
    role: Role | null;
    decision: ApprovalDecision;
    comment: string | null;
    decidedAt: ISODateString;
    isInvalidated: boolean;
  }[];
  history: ReportVersion[];
  checks: {
    runId: UUID;
    ranAt: ISODateString;
    passedGating: boolean;
    results: {
      ruleName: string;
      ruleVersion: number;
      severity: RuleSeverity;
      status: CheckResultStatus;
      explanation: string | null;
    }[];
  } | null;
  generatedAt: ISODateString;
}
