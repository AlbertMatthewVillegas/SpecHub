import type { ApprovalDecision, ChangeRequestStatus, ConflictResolutionChoice, ISODateString, Role, UUID } from "./common";

/* ───────────── Change requests & merging (Features 4 & 6) ───────────── */

export interface ChangeRequest {
  id: UUID;
  documentId: UUID;
  sourceBranchId: UUID;
  targetBranchId: UUID;
  title: string;
  description: string;
  status: ChangeRequestStatus;
  createdById: UUID;
  mergedCommitId?: UUID;
  closedById?: UUID;
  closedAt?: ISODateString;
  createdAt: ISODateString;
  updatedAt: ISODateString;
}

/** Comment on a CR or a single change within it (FR-4.5). */
export interface ChangeRequestComment {
  id: UUID;
  changeRequestId: UUID;
  diffEntryId?: UUID;
  blockId?: UUID;
  authorId: UUID;
  body: string;
  createdAt: ISODateString;
}

export interface MergeConflict {
  id: UUID;
  changeRequestId: UUID;
  blockId: UUID;
  baseContent?: unknown;
  sourceContent: unknown; // "theirs"
  targetContent: unknown; // "mine"
  resolution?: ConflictResolutionChoice;
  resolvedContent?: unknown;
  resolvedById?: UUID;
  resolvedAt?: ISODateString;
}

export interface Approval {
  id: UUID;
  changeRequestId: UUID;
  approverId: UUID; // must differ from CR author (FR-6.4)
  approverRole: Role;
  decision: ApprovalDecision;
  atCommitId: UUID; // approval is for this head (FR-6.5)
  isInvalidated: boolean; // set when new commits are pushed (FR-6.5)
  comment?: string;
  createdAt: ISODateString;
}

export interface BranchProtection {
  id: UUID;
  branchId: UUID;
  requiredApprovals: number; // FR-6.1
  requiredApproverRoles: Role[];
  allowedApproverGroupIds: UUID[]; // FR-8.6
  allowedMergerGroupIds: UUID[];
  requireGatingChecksPass: boolean;
  invalidateApprovalsOnNewCommit: boolean;
  updatedById: UUID;
  updatedAt: ISODateString;
}
