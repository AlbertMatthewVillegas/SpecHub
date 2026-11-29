import type { AuditAction, ISODateString, UUID } from "./common";

/* ───────────── Audit & reports (Feature 7) ───────────── */

/** Append-only, hash-chained (FR-7.2 / 7.3). */
export interface AuditEntry {
  id: UUID;
  sequence: number;
  actorId?: UUID;
  action: AuditAction;
  documentId?: UUID;
  commitId?: UUID;
  targetType?: string;
  targetId?: UUID;
  result?: string;
  details?: Record<string, unknown>;
  occurredAt: ISODateString;
  previousHash: string | null;
  entryHash: string;
}

export interface AuditIntegrityCheck {
  id: UUID;
  runById: UUID;
  fromSequence: number;
  toSequence: number;
  isValid: boolean;
  firstBrokenSequence?: number; // FR-7.4
  ranAt: ISODateString;
}

export interface ComplianceReport {
  id: UUID;
  documentId: UUID;
  commitId: UUID;
  generatedById: UUID;
  approverId?: UUID;
  approvedAt?: ISODateString;
  checkRunId?: UUID;
  format: "PDF" | "CSV";
  generatedAt: ISODateString; // within 30s (NFR-PERF.6)
}
