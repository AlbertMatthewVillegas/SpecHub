import type { DocumentBlockType, ExportFormat, ImportFormat, ISODateString, UUID } from "./common";

/* ───────────── Documents & editing (Feature 1) ───────────── */

export interface Document {
  id: UUID;
  title: string;
  ownerId: UUID;
  defaultBranchId: UUID;
  approvedCommitId?: UUID; // exactly one authoritative version (FR-2.6)
  createdAt: ISODateString;
  updatedAt: ISODateString;
}

/** Structured content snapshot attached to a Commit. */
export interface DocumentBlock {
  id: UUID; // stable clause/paragraph id, used for diff and merge
  commitId: UUID;
  parentBlockId?: UUID;
  type: DocumentBlockType;
  position: number;
  clauseNumber?: string; // e.g. "3.2.1"
  content: unknown; // rich-text JSON (e.g. ProseMirror/Yjs node)
  contentHash: string;
}

/** Comment anchored to specific text; supports replies and resolve (FR-1.3). */
export interface Comment {
  id: UUID;
  documentId: UUID;
  commitId?: UUID;
  blockId?: UUID;
  anchorStart?: number;
  anchorEnd?: number;
  parentCommentId?: UUID; // reply thread
  authorId: UUID;
  body: string;
  isResolved: boolean;
  resolvedById?: UUID;
  createdAt: ISODateString;
}

/** Unsaved working state for autosave / crash recovery (FR-1.4, NFR-REL.2). */
export interface DraftSnapshot {
  id: UUID;
  documentId: UUID;
  branchId: UUID;
  userId: UUID;
  yjsState: Uint8Array | string; // real-time collab state
  savedAt: ISODateString;
}

export interface ImportExportRecord {
  id: UUID;
  documentId: UUID;
  commitId?: UUID;
  userId: UUID;
  direction: "IMPORT" | "EXPORT";
  format: ExportFormat | ImportFormat;
  /** FR-2.7: exports of non-approved versions carry a warning. */
  isApprovedVersion?: boolean;
  createdAt: ISODateString;
}
