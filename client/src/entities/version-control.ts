import type { DiffChangeType, ISODateString, UUID } from "./common";

/* ───────────── Version control (Features 2 & 3) ───────────── */

export interface Branch {
  id: UUID;
  documentId: UUID;
  name: string;
  headCommitId?: UUID;
  createdById: UUID;
  createdAt: ISODateString;
  isDeleted: boolean;
}

/** Immutable once written (FR-3.2). */
export interface Commit {
  id: UUID;
  documentId: UUID;
  branchId: UUID;
  parentCommitIds: UUID[]; // 2 parents on a merge commit
  authorId: UUID; // required (FR-3.1)
  rationale: string; // required, non-empty (FR-3.1)
  isRestore: boolean; // FR-2.5
  restoredFromCommitId?: UUID;
  isApproved: boolean; // true for the single authoritative one
  contentHash: string;
  createdAt: ISODateString;
}

export interface Tag {
  id: UUID;
  documentId: UUID;
  commitId: UUID;
  name: string; // e.g. "v2.0 approved" (FR-2.3)
  createdById: UUID;
  createdAt: ISODateString;
}

/** Paragraph/clause-level diff between two commits (FR-3.3 / 3.4 / 3.5). */
export interface DiffEntry {
  id: UUID;
  fromCommitId: UUID;
  toCommitId: UUID;
  blockId: UUID;
  changeType: DiffChangeType;
  before?: unknown;
  after?: unknown;
  attributedCommitId: UUID; // gives author + rationale
}
