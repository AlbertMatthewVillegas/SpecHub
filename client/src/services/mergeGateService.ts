import type { ApprovalDecision, ChangeRequestStatus, Role, UUID } from '../entities/common'
import { apiFetch, describeError } from './apiClient'
import authService from './authservice'
import { DocumentRequestError } from './documentService'

export const APPROVAL_COMMENT_MAX = 255
export const REQUIRED_APPROVALS_MAX = 10

/** What a protected branch asks for before a merge (FR-6.1). */
export interface BranchProtectionRules {
  requiredApprovals: number
  /** Roles that must each be covered by at least one of the approvals. */
  requiredApproverRoles: Role[]
  requireGatingChecksPass: boolean
  invalidateApprovalsOnNewCommit: boolean
}

/** The groups that may approve and merge (FR-8.6): null for any group, empty if the chosen ones were deleted. */
export interface BranchGroups {
  approverGroupIds: UUID[] | null
  mergerGroupIds: UUID[] | null
}

export interface ProtectedBranch {
  branchId: UUID
  name: string
  isDefault: boolean
  /** Null when the branch is not protected. */
  protection: (BranchProtectionRules & BranchGroups) | null
}

export interface BranchProtectionSettings {
  documentId: UUID
  canConfigure: boolean
  /** Only administrators choose the groups (FR-8.6). */
  canConfigureGroups: boolean
  /** The roles that can approve, so the ones an approval can be required from. */
  approverRoles: Role[]
  groups: { id: UUID, name: string }[]
  branches: ProtectedBranch[]
}

export interface ReviewDecision {
  id: UUID
  approverId: UUID
  approverName: string | null
  approverRole: Role | null
  decision: ApprovalDecision
  comment: string | null
  createdAt: string | null
  /** False once a new commit, or someone, invalidated it (FR-6.5). */
  isCurrent: boolean
}

export type GateCheckState = 'PASSED' | 'FAILED' | 'OUTDATED' | 'NOT_RUN'

/**
 * Whether a change request meets its target branch's gates (FR-6.2, FR-6.3): for merging while it is open, and for
 * making the merged version the approved version afterwards.
 */
export interface MergeGateStatus {
  changeRequestId: UUID
  documentId: UUID
  status: ChangeRequestStatus
  isProtected: boolean
  satisfied: boolean
  blockers: string[]
  /** The version under review; send it back when deciding. */
  sourceHeadCommitId: UUID | null
  checks: {
    required: boolean
    state: GateCheckState
    runId: UUID | null
    completedAt: string | null
    failures: { ruleName: string, explanation: string }[]
  }
  approvals: {
    requiredCount: number
    approvedCount: number
    requiredRoles: Role[]
    missingRoles: Role[]
    decisions: ReviewDecision[]
  }
  /** Why the current user cannot review, or null. */
  cannotDecideReason: string | null
  canApprove: boolean
  canInvalidate: boolean
  canRunChecks: boolean
  /** Set once the request is merged into the default branch. */
  mergedVersion: { commitId: UUID, isApproved: boolean, approvedCommitId: UUID | null, canSetApproved: boolean } | null
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')

const branchMoved = 'The branch has changed since this page was loaded, or the request was closed. Reload and review it again.'

const errorMessages: Record<string, Partial<Record<number, string>>> = {
  'protect the branch': {
    400: `Require between 0 and ${REQUIRED_APPROVALS_MAX} approvals, with at least one for each required role.`,
    404: 'This branch could not be found. It may have been deleted.',
  },
  'remove the protection': {
    403: 'Only document administrators can remove protection that limits which groups approve or merge.',
    404: 'This branch could not be found. It may have been deleted.',
  },
  'check the merge gates': {
    404: 'This change request could not be found.',
    423: 'The merge gates are not met yet.',
  },
  'approve the change request': {
    400: `Comments can be up to ${APPROVAL_COMMENT_MAX} characters.`,
    403: 'You cannot approve this change request. It needs an approving role and membership of any groups chosen for the branch, and authors cannot approve their own.',
    409: branchMoved,
  },
  'request changes': {
    400: `Say what needs to change, in up to ${APPROVAL_COMMENT_MAX} characters.`,
    403: 'You cannot review this change request. It needs an approving role and membership of any groups chosen for the branch, and authors cannot review their own.',
    409: branchMoved,
  },
  'clear the reviews': { 409: 'This change request is already closed.' },
  'set the approved version': {
    400: 'Only a version merged into the default branch can be approved.',
    409: 'Someone approved another version since this page was loaded. Reload and try again.',
    423: 'The merge gates are not met for this version, so it cannot be approved.',
  },
}

function getRequestError(status: number, action: string) {
  if (status === 401) {
    return 'Your session has expired. Please log in again.'
  }
  const specific = errorMessages[action]?.[status]
  if (specific) {
    return specific
  }
  if (status === 403) {
    return `You do not have permission to ${action}.`
  }
  return `Unable to ${action}. Please try again.`
}

async function requestMergeGates(path: string, action: string, init?: RequestInit): Promise<unknown> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new Error('Your session has expired. Please log in again.')
  }
  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${token}`)
  const response = await apiFetch(`${apiBaseUrl}/api/merge-gates${path}`, { ...init, headers })
  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
    }
    throw new DocumentRequestError(response.status, await describeError(response, getRequestError(response.status, action)))
  }
  return response.json()
}

function jsonBody(method: 'POST' | 'PUT', body: unknown): RequestInit {
  return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function isProtectedBranch(value: unknown): value is ProtectedBranch {
  return isRecord(value)
    && typeof value.branchId === 'string'
    && typeof value.name === 'string'
    && typeof value.isDefault === 'boolean'
    && (value.protection === null || (isRecord(value.protection)
      && typeof value.protection.requiredApprovals === 'number'
      && Array.isArray(value.protection.requiredApproverRoles)
      && typeof value.protection.requireGatingChecksPass === 'boolean'
      && typeof value.protection.invalidateApprovalsOnNewCommit === 'boolean'))
}

function parseSettings(value: unknown): BranchProtectionSettings {
  if (isRecord(value)
    && typeof value.documentId === 'string'
    && typeof value.canConfigure === 'boolean'
    && typeof value.canConfigureGroups === 'boolean'
    && Array.isArray(value.groups)
    && Array.isArray(value.approverRoles)
    && Array.isArray(value.branches)
    && value.branches.every(isProtectedBranch)) {
    return value as unknown as BranchProtectionSettings
  }
  throw new Error('The server returned an invalid branch protection response.')
}

const checkStates = new Set(['PASSED', 'FAILED', 'OUTDATED', 'NOT_RUN'])

function parseStatus(value: unknown): MergeGateStatus {
  if (isRecord(value)
    && typeof value.changeRequestId === 'string'
    && typeof value.isProtected === 'boolean'
    && typeof value.satisfied === 'boolean'
    && Array.isArray(value.blockers)
    && isRecord(value.checks)
    && checkStates.has(String(value.checks.state))
    && Array.isArray(value.checks.failures)
    && isRecord(value.approvals)
    && typeof value.approvals.approvedCount === 'number'
    && Array.isArray(value.approvals.requiredRoles)
    && Array.isArray(value.approvals.missingRoles)
    && Array.isArray(value.approvals.decisions)
    && (value.mergedVersion === null || isRecord(value.mergedVersion))) {
    return value as unknown as MergeGateStatus
  }
  throw new Error('The server returned an invalid merge gate response.')
}

function forRequest(changeRequestId: UUID) {
  return `?${new URLSearchParams({ changeRequestId })}`
}

const mergeGateService = {
  /** FR-6.1 (Must): A document's branches and how each is protected. */
  async getBranchProtections(documentId: UUID): Promise<BranchProtectionSettings> {
    return parseSettings(await requestMergeGates(
      `/branch-protection?${new URLSearchParams({ documentId })}`, 'load the branch protection'))
  },
  /** FR-6.1 (Must): Protect a branch and configure approval requirements. */
  async protectBranch(branchId: UUID, rules: BranchProtectionRules): Promise<BranchProtectionSettings> {
    return parseSettings(await requestMergeGates(
      '/branch-protection', 'protect the branch', jsonBody('PUT', { branchId, ...rules })))
  },
  /** FR-6.1 (Must): Stop protecting a branch. */
  async unprotectBranch(branchId: UUID): Promise<BranchProtectionSettings> {
    return parseSettings(await requestMergeGates(
      `/branch-protection?${new URLSearchParams({ branchId })}`, 'remove the protection', { method: 'DELETE' }))
  },
  /** FR-6.2 (Must): Ensure gating checks pass before merging or publishing; rejects with 423 if not. */
  async assertGatingChecksPass(changeRequestId: UUID): Promise<MergeGateStatus> {
    return parseStatus(await requestMergeGates(
      `/checks/assert-passing${forRequest(changeRequestId)}`, 'check the merge gates', { method: 'POST' }))
  },
  /** FR-6.3 (Must): Ensure required approvals are recorded; rejects with 423 if not. */
  async assertRequiredApprovalsMet(changeRequestId: UUID): Promise<MergeGateStatus> {
    return parseStatus(await requestMergeGates(
      `/approvals/assert-required${forRequest(changeRequestId)}`, 'check the merge gates', { method: 'POST' }))
  },
  /** FR-6.2, FR-6.3 (Must): Get merge gate status. */
  async getMergeGateStatus(changeRequestId: UUID): Promise<MergeGateStatus> {
    return parseStatus(await requestMergeGates(forRequest(changeRequestId), 'check the merge gates'))
  },
  /** FR-6.3, FR-6.4 (Must): Approve a change request, in the version that was reviewed. */
  async approveChangeRequest(changeRequestId: UUID, sourceHeadCommitId: UUID, comment?: string): Promise<MergeGateStatus> {
    return parseStatus(await requestMergeGates('/approvals', 'approve the change request',
      jsonBody('POST', { changeRequestId, sourceHeadCommitId, comment: comment?.trim() || null })))
  },
  /** FR-6.3 (Must): Decline to approve, saying what must change. The change request stays open. */
  async rejectApproval(changeRequestId: UUID, sourceHeadCommitId: UUID, comment: string): Promise<MergeGateStatus> {
    return parseStatus(await requestMergeGates('/approvals/reject', 'request changes',
      jsonBody('POST', { changeRequestId, sourceHeadCommitId, comment: comment.trim() })))
  },
  /** FR-6.5 (Should): Clear the reviews, so the request must be reviewed again. New commits do this by themselves. */
  async invalidateApprovals(changeRequestId: UUID): Promise<MergeGateStatus> {
    return parseStatus(await requestMergeGates(
      `/approvals/invalidate${forRequest(changeRequestId)}`, 'clear the reviews', { method: 'POST' }))
  },
  /** FR-6.6 (Must): Set the merged version as the approved version. */
  async setApprovedVersion(changeRequestId: UUID, expectedApprovedCommitId: UUID | null): Promise<void> {
    await requestMergeGates('/approved-version', 'set the approved version',
      jsonBody('PUT', { changeRequestId, expectedApprovedCommitId }))
  },
}

export default mergeGateService
