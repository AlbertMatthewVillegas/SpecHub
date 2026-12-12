import type {
  ChangeRequestStatus,
  ConflictResolutionChoice,
  DocumentBlockType,
  Permission,
  UUID,
} from '../entities/common'
import { apiFetch, describeError, isPage, type Page } from './apiClient'
import authService from './authservice'
import { DocumentRequestError, type DocumentBlockInput } from './documentService'

export const CHANGE_REQUEST_TITLE_MAX = 160
export const CHANGE_REQUEST_DESCRIPTION_MAX = 1000
export const CHANGE_REQUEST_REASON_MAX = 1000
export const CHANGE_REQUEST_COMMENT_MAX = 4000
export const MERGE_RATIONALE_MAX = 500

/** A change request as returned when it is created (FR-4.1). */
export interface ChangeRequest {
  id: UUID
  documentId: UUID
  sourceBranchId: UUID
  targetBranchId: UUID
  title: string
  description: string | null
  status: ChangeRequestStatus
  createdById: UUID | null
  mergedCommitId: UUID | null
  closedById: UUID | null
  closedAt: string | null
  closingComment: string | null
  createdAt: string | null
  updatedAt: string | null
}

/** A change request in a document's list (FR-4.1, FR-4.6). */
export interface ChangeRequestSummary {
  id: UUID
  documentId: UUID
  title: string
  status: ChangeRequestStatus
  sourceBranchId: UUID
  sourceBranchName: string | null
  targetBranchId: UUID
  targetBranchName: string | null
  createdById: UUID | null
  createdByName: string | null
  createdAt: string | null
  updatedAt: string | null
  closedAt: string | null
  commentCount: number
}

/** A block shown in a merge conflict. */
export interface ConflictBlock {
  id: UUID | null
  type: DocumentBlockType
  clauseNumber: string | null
  text: string
  depth: number | null
}

/**
 * Blocks both branches changed differently since they split (FR-4.3). "Mine" is the change request's branch
 * (`source`); "theirs" is the branch it merges into (`target`).
 */
export interface MergeConflict {
  id: UUID
  index: number
  base: ConflictBlock[]
  source: ConflictBlock[]
  target: ConflictBlock[]
  resolution: ConflictResolutionChoice | null
  /** What the merge will use, once resolved. */
  resolvedBlocks: ConflictBlock[] | null
  resolvedById: UUID | null
  resolvedByName: string | null
  resolvedAt: string | null
}

export type MergeState = 'MERGED' | 'CLOSED' | 'UP_TO_DATE' | 'CLEAN' | 'CONFLICTS'

/** Whether and how a change request can be merged (FR-4.2, FR-4.4). */
export interface MergeStatus {
  state: MergeState
  /** The branch heads this status was worked out for; send them back when resolving or merging. */
  sourceHeadCommitId: UUID | null
  targetHeadCommitId: UUID | null
  baseCommitId: UUID | null
  conflicts: MergeConflict[]
  unresolvedCount: number
  canMerge: boolean
  blockedReason: string | null
}

/** A comment on a change request, or on one change in it when blockId is set (FR-4.5). */
export interface ChangeRequestComment {
  id: UUID
  changeRequestId: UUID
  blockId: UUID | null
  commitId: UUID | null
  anchorText: string | null
  authorId: UUID | null
  authorName: string | null
  body: string
  createdAt: string | null
}

export interface ChangeRequestDetail {
  id: UUID
  documentId: UUID
  documentTitle: string | null
  defaultBranchId: UUID | null
  title: string
  description: string | null
  status: ChangeRequestStatus
  sourceBranchId: UUID
  sourceBranchName: string | null
  sourceBranchDeleted: boolean
  targetBranchId: UUID
  targetBranchName: string | null
  createdById: UUID | null
  createdByName: string | null
  createdAt: string | null
  updatedAt: string | null
  mergedCommitId: UUID | null
  closedById: UUID | null
  closedByName: string | null
  closedAt: string | null
  closingComment: string | null
  merge: MergeStatus
  /** The latest compliance run on the request (FR-5.4), or null. */
  compliance: { runId: UUID, commitId: UUID | null, passedGating: boolean, completedAt: string | null } | null
  comments: ChangeRequestComment[]
  permissions: Permission[]
  isAuthor: boolean
}

export interface CreateChangeRequestInput {
  sourceBranchId: UUID
  targetBranchId: UUID
  title: string
  description?: string | null
}

/** The branch heads the user reviewed; the server refuses the action if either branch has moved since. */
export interface ReviewedHeads {
  sourceHeadCommitId: UUID
  targetHeadCommitId: UUID
}

export interface CommentInput {
  body: string
  /** Comment on one change: the changed block, in the version it appears in. */
  blockId?: UUID | null
  commitId?: UUID | null
  anchorText?: string | null
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')

const branchesMoved = 'One of the branches has changed since this page was loaded. Reload the change request and review it again.'

const errorMessages: Record<string, Partial<Record<number, string>>> = {
  'propose changes': {
    400: `Give the change request a title (up to ${CHANGE_REQUEST_TITLE_MAX} characters) and choose a different branch to merge into.`,
    409: 'This branch already has an open change request into that branch, or has no changes that branch does not already have.',
  },
  'load change requests': { 400: 'This document could not be found.' },
  'load the change request': { 404: 'This change request could not be found.' },
  'check for conflicts': { 404: 'This change request could not be found.' },
  'resolve the conflict': {
    400: 'The edited content is not valid. Check that every block has text.',
    404: 'This conflict no longer exists. Reload the change request.',
    409: `${branchesMoved} If the request was closed meanwhile, it can no longer be changed.`,
  },
  'merge the change request': {
    403: 'You cannot merge this change request. Your role, or the groups chosen for the target branch, do not allow it.',
    409: 'This change request cannot be merged: a branch has changed since you reviewed it, a conflict is not resolved, or the request is already closed. Reload it and try again.',
    423: 'The target branch is protected and its merge gates are not met: it still needs approvals or passing compliance checks.',
  },
  'comment on the change request': {
    400: `Comments are 1 to ${CHANGE_REQUEST_COMMENT_MAX} characters.`,
  },
  'reject the change request': {
    400: `The reason must be no more than ${CHANGE_REQUEST_REASON_MAX} characters.`,
    409: 'This change request is already closed.',
  },
  'withdraw the change request': {
    400: `The reason must be no more than ${CHANGE_REQUEST_REASON_MAX} characters.`,
    409: 'This change request is already closed.',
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
  if (status === 404) {
    return 'This change request or one of its branches could not be found.'
  }
  if (status === 409) {
    return branchesMoved
  }
  return `Unable to ${action}. Please try again.`
}

async function requestChangeRequests(path: string, action: string, init?: RequestInit): Promise<unknown> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new Error('Your session has expired. Please log in again.')
  }
  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${token}`)
  const response = await apiFetch(`${apiBaseUrl}/api/change-requests${path}`, { ...init, headers })
  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
    }
    throw new DocumentRequestError(response.status, await describeError(response, getRequestError(response.status, action)))
  }
  return response.status === 204 ? null : response.json()
}

function jsonBody(body: unknown): RequestInit {
  return { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

function invalidResponse(): never {
  throw new Error('The server returned an invalid change request response.')
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function isOptionalString(value: unknown): boolean {
  return value === null || value === undefined || typeof value === 'string'
}

const statuses = new Set(['OPEN', 'MERGED', 'REJECTED', 'WITHDRAWN'])
const mergeStates = new Set(['MERGED', 'CLOSED', 'UP_TO_DATE', 'CLEAN', 'CONFLICTS'])
const choices = new Set(['KEEP_THEIRS', 'KEEP_MINE', 'MANUAL_EDIT'])

function hasRequestFields(value: unknown): value is Record<string, unknown> {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.documentId === 'string'
    && typeof value.title === 'string'
    && statuses.has(String(value.status))
}

function isChangeRequest(value: unknown): value is ChangeRequest {
  return hasRequestFields(value)
}

function isSummary(value: unknown): value is ChangeRequestSummary {
  return hasRequestFields(value)
    && isOptionalString(value.sourceBranchName)
    && isOptionalString(value.targetBranchName)
    && typeof value.commentCount === 'number'
}

function isConflictBlock(value: unknown): value is ConflictBlock {
  return isRecord(value) && typeof value.text === 'string' && typeof value.type === 'string'
}

function isBlockList(value: unknown): value is ConflictBlock[] {
  return Array.isArray(value) && value.every(isConflictBlock)
}

function isConflict(value: unknown): value is MergeConflict {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.index === 'number'
    && isBlockList(value.base)
    && isBlockList(value.source)
    && isBlockList(value.target)
    && (value.resolution === null || value.resolution === undefined || choices.has(String(value.resolution)))
    && (value.resolvedBlocks === null || value.resolvedBlocks === undefined || isBlockList(value.resolvedBlocks))
}

function isMergeStatus(value: unknown): value is MergeStatus {
  return isRecord(value)
    && mergeStates.has(String(value.state))
    && Array.isArray(value.conflicts)
    && value.conflicts.every(isConflict)
    && typeof value.unresolvedCount === 'number'
    && typeof value.canMerge === 'boolean'
}

function isComment(value: unknown): value is ChangeRequestComment {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.body === 'string'
    && isOptionalString(value.authorName)
}

function isDetail(value: unknown): value is ChangeRequestDetail {
  return hasRequestFields(value)
    && isMergeStatus(value.merge)
    && Array.isArray(value.comments)
    && value.comments.every(isComment)
    && Array.isArray(value.permissions)
    && typeof value.isAuthor === 'boolean'
}

function closeBody(reason: string | null | undefined) {
  const trimmed = reason?.trim()
  return jsonBody({ reason: trimmed ? trimmed : null })
}

const changeRequestService = {
  /** FR-4.1 (Must): Propose a branch's changes for merging into another branch. */
  async createChangeRequest(input: CreateChangeRequestInput): Promise<ChangeRequest> {
    const result = await requestChangeRequests('', 'propose changes', jsonBody({
      sourceBranchId: input.sourceBranchId,
      targetBranchId: input.targetBranchId,
      title: input.title.trim(),
      description: input.description?.trim() || null,
    }))
    return isChangeRequest(result) ? result : invalidResponse()
  },

  /** FR-4.1: One page of a document's change requests, newest first; optionally only those with one status. */
  async listChangeRequests(
    documentId: UUID, status: ChangeRequestStatus | null, page: number, size = 20,
  ): Promise<Page<ChangeRequestSummary>> {
    const params = new URLSearchParams({ documentId, page: String(page), size: String(size) })
    if (status) {
      params.set('status', status)
    }
    const result = await requestChangeRequests(`?${params}`, 'load change requests')
    return isPage(result, isSummary) ? result : invalidResponse()
  },

  /** Every change request with one status. */
  async listAllChangeRequests(documentId: UUID, status: ChangeRequestStatus): Promise<ChangeRequestSummary[]> {
    const found: ChangeRequestSummary[] = []
    for (let page = 0; ; page += 1) {
      const result = await changeRequestService.listChangeRequests(documentId, status, page, 100)
      found.push(...result.items)
      if (page + 1 >= result.totalPages) {
        return found
      }
    }
  },

  /** Everything the change request page shows, with its merge status worked out afresh. */
  async getChangeRequest(changeRequestId: UUID): Promise<ChangeRequestDetail> {
    const result = await requestChangeRequests(`/${changeRequestId}`, 'load the change request')
    return isDetail(result) ? result : invalidResponse()
  },

  /** FR-4.2 (Must): Detect conflicts before merging. */
  async detectConflicts(changeRequestId: UUID): Promise<MergeStatus> {
    const result = await requestChangeRequests(`/${changeRequestId}/conflicts/detect`, 'check for conflicts', { method: 'POST' })
    return isMergeStatus(result) ? result : invalidResponse()
  },

  /** FR-4.3 (Must): Get the conflict view. */
  async getConflictView(changeRequestId: UUID): Promise<MergeStatus> {
    const result = await requestChangeRequests(`/${changeRequestId}/conflicts`, 'check for conflicts')
    return isMergeStatus(result) ? result : invalidResponse()
  },

  /**
   * FR-4.3 (Must): Resolve a merge conflict: keep theirs (the target), keep mine (this request's branch), or use
   * edited blocks.
   */
  async resolveConflict(
    changeRequestId: UUID,
    conflictId: UUID,
    choice: ConflictResolutionChoice,
    heads: ReviewedHeads,
    blocks?: DocumentBlockInput[],
  ): Promise<MergeStatus> {
    const result = await requestChangeRequests(
      `/${changeRequestId}/conflicts/${conflictId}/resolve`,
      'resolve the conflict',
      jsonBody({ choice, blocks: choice === 'MANUAL_EDIT' ? blocks ?? [] : null, ...heads }),
    )
    return isMergeStatus(result) ? result : invalidResponse()
  },

  /** FR-4.4 (Must): Merge a change request without overwriting unresolved content. */
  async mergeChangeRequest(changeRequestId: UUID, heads: ReviewedHeads, rationale?: string | null): Promise<ChangeRequestDetail> {
    const result = await requestChangeRequests(`/${changeRequestId}/merge`, 'merge the change request', jsonBody({
      ...heads,
      rationale: rationale?.trim() || null,
    }))
    return isDetail(result) ? result : invalidResponse()
  },

  /** FR-4.4 (Must): Ensure no unresolved conflicts remain; rejects with 409 if any do. */
  async assertNoUnresolvedConflicts(changeRequestId: UUID): Promise<MergeStatus> {
    const result = await requestChangeRequests(
      `/${changeRequestId}/conflicts/assert-resolved`,
      'check for conflicts',
      { method: 'POST' },
    )
    return isMergeStatus(result) ? result : invalidResponse()
  },

  /** FR-4.5 (Should): Comment on a change request, or on one change in it. */
  async commentOnChangeRequest(changeRequestId: UUID, input: CommentInput): Promise<ChangeRequestComment> {
    const result = await requestChangeRequests(`/${changeRequestId}/comments`, 'comment on the change request', jsonBody({
      body: input.body.trim(),
      blockId: input.blockId ?? null,
      commitId: input.commitId ?? null,
      anchorText: input.anchorText ?? null,
    }))
    return isComment(result) ? result : invalidResponse()
  },

  /** FR-4.6 (Must): Reject a change request; the outcome, who and why are recorded. */
  async rejectChangeRequest(changeRequestId: UUID, reason?: string | null): Promise<ChangeRequestDetail> {
    const result = await requestChangeRequests(`/${changeRequestId}/reject`, 'reject the change request', closeBody(reason))
    return isDetail(result) ? result : invalidResponse()
  },

  /** FR-4.6 (Must): Withdraw a change request you opened. */
  async withdrawChangeRequest(changeRequestId: UUID, reason?: string | null): Promise<ChangeRequestDetail> {
    const result = await requestChangeRequests(`/${changeRequestId}/withdraw`, 'withdraw the change request', closeBody(reason))
    return isDetail(result) ? result : invalidResponse()
  },
}

export default changeRequestService
