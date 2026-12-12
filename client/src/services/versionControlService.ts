import type { DocumentBlockType, UUID } from '../entities/common'
import { apiFetch, describeError } from './apiClient'
import authService from './authservice'
import { DocumentRequestError } from './documentService'

/** An active branch of a document (FR-2.2). */
export interface BranchSummary {
  id: UUID
  documentId: UUID
  name: string
  headCommitId: UUID | null
  isDefault: boolean
  createdById: UUID | null
  createdAt: string | null
}

/** One commit in a branch's history, with who made it and why (FR-2.4, FR-3.5). */
export interface CommitHistoryEntry {
  id: UUID
  /** The branch the commit was made on, which can differ from the branch whose history this is. */
  branchId: UUID | null
  branchName: string | null
  parentCommitIds: UUID[]
  authorId: UUID | null
  authorName: string | null
  rationale: string
  isRestore: boolean
  isApproved: boolean
  /** The commit is the head of the branch whose history this is. */
  isHead: boolean
  restoredFromCommitId: UUID | null
  tags: TagSummary[]
  createdAt: string | null
}

/** A tag on a version (FR-2.3). */
export interface TagSummary {
  id: UUID
  name: string
}

export interface DocumentTag extends TagSummary {
  documentId: UUID
  commitId: UUID
  createdById: UUID | null
  createdByName: string | null
  createdAt: string | null
}

/** The document's approved, official version (FR-2.6); commitId is null until one is approved. */
export interface ApprovedVersion {
  documentId: UUID
  commitId: UUID | null
  branchId: UUID | null
  branchName: string | null
  rationale: string | null
  authorId: UUID | null
  authorName: string | null
  committedAt: string | null
  approvedById: UUID | null
  approvedByName: string | null
  approvedAt: string | null
}

export interface NonApprovedWarning {
  documentId: UUID
  commitId: UUID | null
  isApprovedVersion: boolean
  warning: string | null
}

export type ComparisonRowType = 'UNCHANGED' | 'ADDED' | 'DELETED' | 'MODIFIED' | 'MOVED'

export interface ComparedVersion {
  commitId: UUID
  branchId: UUID | null
  branchName: string | null
  rationale: string
  authorId: UUID | null
  authorName: string | null
  createdAt: string | null
  isApproved: boolean
  tags: TagSummary[]
}

export interface ComparedBlock {
  blockId: UUID
  type: DocumentBlockType
  clauseNumber: string | null
  depth: number | null
  text: string
  position: number
}

/** The commit that made a change, with its author and rationale (FR-3.5). */
export interface ChangeAttribution {
  commitId: UUID
  authorId: UUID | null
  authorName: string | null
  rationale: string
  createdAt: string | null
}

export interface ComparisonSegment {
  type: 'EQUAL' | 'INSERT' | 'DELETE'
  text: string
}

/** One row of a side-by-side comparison (FR-3.3, FR-3.4). */
export interface ComparisonRow {
  type: ComparisonRowType
  /** For moved content: where it was (FROM) or where it is now (TO). */
  moveRole: 'FROM' | 'TO' | null
  moveId: number | null
  before: ComparedBlock | null
  after: ComparedBlock | null
  /** The word-level change of a modified block whose text changed. */
  segments: ComparisonSegment[] | null
  /** Only the formatting or numbering of the block changed. */
  formattingOnly: boolean
  attribution: ChangeAttribution | null
}

export interface VersionComparison {
  documentId: UUID
  from: ComparedVersion
  to: ComparedVersion
  summary: { added: number, deleted: number, modified: number, moved: number, unchanged: number }
  /** The older version is in the newer one's history; otherwise some changes have no attribution. */
  fromIsAncestor: boolean
  rows: ComparisonRow[]
}

export interface ApprovedVersionCheck {
  documentId: UUID
  approvedCommitId: UUID | null
  flaggedCommitIds: UUID[]
  consistent: boolean
}

/** A value to filter the history by, with how many of its commits have it. */
export interface HistoryFacet {
  id: UUID
  name: string | null
  count: number
}

export interface CommitHistory {
  branchId: UUID
  branchName: string
  /** Newest first. */
  commits: CommitHistoryEntry[]
  /** More matching commits exist beyond `commits`. */
  hasMore: boolean
  /** How many commits of the history match the filter. */
  matchingCount: number
  /** How many commits the branch's history has. */
  totalCount: number
  /** The authors, branches and tags of the whole history. */
  facets: { authors: HistoryFacet[], branches: HistoryFacet[], tags: HistoryFacet[] }
}

/** FR-3.6: Narrows the history; every field is optional and set fields must all match. */
export interface HistoryFilter {
  authorId?: UUID | null
  /** ISO date-time: commits made at or after it. */
  since?: string | null
  /** ISO date-time: commits made at or before it. */
  until?: string | null
  /** Commits made on this branch rather than inherited from the branch it came from. */
  madeOnBranchId?: UUID | null
  /** Commits with a tag of this name, ignoring case. */
  tag?: string | null
  taggedOnly?: boolean
  /** Text the change description contains. */
  query?: string | null
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')

const errorMessages: Record<string, Partial<Record<number, string>>> = {
  'create branch': {
    400: 'Branch names start with a letter or number and can contain letters, numbers, spaces, ".", "_", "/" and "-" (up to 100 characters).',
    409: 'A branch with that name already exists.',
  },
  'load history': {
    400: 'Check the filters: the start date must not be after the end date.',
    404: 'This branch could not be found. It may have been deleted.',
  },
  'rename branch': {
    400: 'Branch names start with a letter or number and can contain letters, numbers, spaces, ".", "_", "/" and "-" (up to 100 characters).',
    404: 'This branch could not be found. It may have been deleted.',
    409: 'A branch with that name already exists.',
  },
  'delete branch': {
    404: 'This branch could not be found. It may already have been deleted.',
    409: 'This branch cannot be deleted: it is the default branch, is protected, or has open change requests.',
  },
  'tag version': {
    400: 'Tag names are 1 to 100 characters and cannot contain control characters.',
    409: 'A tag with that name already exists in this document.',
  },
  'remove tag': { 404: 'This tag has already been removed.' },
  'set the approved version': {
    400: 'Only versions in the default branch\'s history can be approved. Merge the change into the default branch first.',
    409: 'Someone approved another version since this page was loaded. Refresh the history and try again.',
    423: 'The default branch is protected, and this version does not have the approvals or passing compliance checks it requires.',
  },
  'compare versions': { 404: 'One of these versions could not be found.' },
  'restore version': {
    400: 'This version could not be restored. Check the change description; the latest version cannot be restored onto itself.',
    404: 'This version or branch could not be found.',
    409: 'Someone saved a newer version of this branch. Go back to the latest version and try again.',
    423: 'This branch is protected. Restore the version on another branch and propose it in a change request.',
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
    return 'This document could not be found.'
  }
  return `Unable to ${action}. Please try again.`
}

async function requestVersionControl(path: string, action: string, init?: RequestInit): Promise<unknown> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new Error('Your session has expired. Please log in again.')
  }
  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${token}`)
  const response = await apiFetch(`${apiBaseUrl}/api/version-control${path}`, { ...init, headers })
  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
    }
    throw new DocumentRequestError(response.status, await describeError(response, getRequestError(response.status, action)))
  }
  return response.status === 204 ? null : response.json()
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function isOptionalString(value: unknown): value is string | null {
  return value === null || value === undefined || typeof value === 'string'
}

function isBranch(value: unknown): value is BranchSummary {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.documentId === 'string'
    && typeof value.name === 'string'
    && isOptionalString(value.headCommitId)
    && typeof value.isDefault === 'boolean'
}

function isHistoryEntry(value: unknown): value is CommitHistoryEntry {
  return isRecord(value)
    && typeof value.id === 'string'
    && isOptionalString(value.branchId)
    && isOptionalString(value.branchName)
    && Array.isArray(value.parentCommitIds)
    && isOptionalString(value.authorId)
    && isOptionalString(value.authorName)
    && typeof value.rationale === 'string'
    && typeof value.isRestore === 'boolean'
    && typeof value.isApproved === 'boolean'
    && typeof value.isHead === 'boolean'
    && isOptionalString(value.restoredFromCommitId)
    && Array.isArray(value.tags)
    && value.tags.every(isTagSummary)
    && isOptionalString(value.createdAt)
}

function isTagSummary(value: unknown): value is TagSummary {
  return isRecord(value) && typeof value.id === 'string' && typeof value.name === 'string'
}

function isTag(value: unknown): value is DocumentTag {
  return isTagSummary(value)
    && isRecord(value)
    && typeof value.documentId === 'string'
    && typeof value.commitId === 'string'
    && isOptionalString(value.createdByName)
    && isOptionalString(value.createdAt)
}

function isApprovedVersion(value: unknown): value is ApprovedVersion {
  return isRecord(value)
    && typeof value.documentId === 'string'
    && isOptionalString(value.commitId)
    && isOptionalString(value.rationale)
    && isOptionalString(value.authorName)
    && isOptionalString(value.approvedByName)
    && isOptionalString(value.approvedAt)
}

function isWarning(value: unknown): value is NonApprovedWarning {
  return isRecord(value)
    && typeof value.documentId === 'string'
    && typeof value.isApprovedVersion === 'boolean'
    && isOptionalString(value.warning)
}

function isComparedVersion(value: unknown): value is ComparedVersion {
  return isRecord(value)
    && typeof value.commitId === 'string'
    && typeof value.rationale === 'string'
    && isOptionalString(value.authorName)
    && typeof value.isApproved === 'boolean'
    && Array.isArray(value.tags)
    && value.tags.every(isTagSummary)
}

function isComparedBlock(value: unknown): value is ComparedBlock {
  return isRecord(value)
    && typeof value.blockId === 'string'
    && typeof value.type === 'string'
    && isOptionalString(value.clauseNumber)
    && (value.depth === null || value.depth === undefined || typeof value.depth === 'number')
    && typeof value.text === 'string'
}

const rowTypes = new Set(['UNCHANGED', 'ADDED', 'DELETED', 'MODIFIED', 'MOVED'])
const segmentTypes = new Set(['EQUAL', 'INSERT', 'DELETE'])

function isComparisonRow(value: unknown): value is ComparisonRow {
  return isRecord(value)
    && typeof value.type === 'string'
    && rowTypes.has(value.type)
    && (value.moveRole === null || value.moveRole === 'FROM' || value.moveRole === 'TO')
    && (value.before === null || isComparedBlock(value.before))
    && (value.after === null || isComparedBlock(value.after))
    && (value.segments === null || (Array.isArray(value.segments) && value.segments.every((segment) => (
      isRecord(segment) && typeof segment.type === 'string' && segmentTypes.has(segment.type) && typeof segment.text === 'string'))))
    && typeof value.formattingOnly === 'boolean'
    && (value.attribution === null || (isRecord(value.attribution) && typeof value.attribution.commitId === 'string'))
}

function isComparison(value: unknown): value is VersionComparison {
  return isRecord(value)
    && isComparedVersion(value.from)
    && isComparedVersion(value.to)
    && isRecord(value.summary)
    && typeof value.fromIsAncestor === 'boolean'
    && Array.isArray(value.rows)
    && value.rows.every(isComparisonRow)
}

function isApprovedCheck(value: unknown): value is ApprovedVersionCheck {
  return isRecord(value)
    && typeof value.documentId === 'string'
    && Array.isArray(value.flaggedCommitIds)
    && typeof value.consistent === 'boolean'
}

function isFacetList(value: unknown): value is HistoryFacet[] {
  return Array.isArray(value) && value.every((facet) => (
    isRecord(facet) && typeof facet.id === 'string' && isOptionalString(facet.name) && typeof facet.count === 'number'))
}

function isHistory(value: unknown): value is CommitHistory {
  return isRecord(value)
    && typeof value.branchId === 'string'
    && typeof value.branchName === 'string'
    && Array.isArray(value.commits)
    && value.commits.every(isHistoryEntry)
    && typeof value.hasMore === 'boolean'
    && typeof value.matchingCount === 'number'
    && typeof value.totalCount === 'number'
    && isRecord(value.facets)
    && isFacetList(value.facets.authors)
    && isFacetList(value.facets.branches)
    && isFacetList(value.facets.tags)
}

/** A commit as created by the server (FR-2.1, FR-2.5). */
export interface CommitSummary {
  id: UUID
  documentId: UUID
  branchId: UUID
  authorId: UUID
  rationale: string
  isRestore: boolean
  restoredFromCommitId: UUID | null
  createdAt: string
}

function isCommit(value: unknown): value is CommitSummary {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.branchId === 'string'
    && typeof value.rationale === 'string'
    && typeof value.isRestore === 'boolean'
    && isOptionalString(value.restoredFromCommitId)
}

function jsonBody(method: string, body: unknown): RequestInit {
  return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

function invalidResponse(): never {
  throw new Error('The server returned an invalid version history response.')
}

const versionControlService = {
  /** FR-2.1 (Must): Save document state as a commit. Use documentService.updateDocumentBlocks from the editor. */
  createCommit: (): void => undefined,
  /** FR-2.2 (Must): List a document's active branches, the default branch first. */
  async listBranches(documentId: UUID): Promise<BranchSummary[]> {
    const result = await requestVersionControl(
      `/branches?documentId=${encodeURIComponent(documentId)}`, 'load branches')
    return Array.isArray(result) && result.every(isBranch) ? result : invalidResponse()
  },
  /** FR-2.2 (Must): Create a branch starting at a commit, by default the head of the default branch. */
  async createBranch(documentId: UUID, name: string, fromCommitId: UUID | null): Promise<BranchSummary> {
    const result = await requestVersionControl(
      '/branches', 'create branch', jsonBody('POST', { documentId, name, fromCommitId }))
    return isBranch(result) ? result : invalidResponse()
  },
  /** FR-2.2 (Must): Rename a branch; names are unique in the document, ignoring case. */
  async renameBranch(branchId: UUID, name: string): Promise<BranchSummary> {
    const result = await requestVersionControl('/branches/rename', 'rename branch', jsonBody('PUT', { branchId, name }))
    return isBranch(result) ? result : invalidResponse()
  },
  /** FR-2.2 (Must): Delete a branch. Its commits stay in the history; the default branch cannot be deleted. */
  async deleteBranch(branchId: UUID): Promise<void> {
    await requestVersionControl(`/branches?branchId=${encodeURIComponent(branchId)}`, 'delete branch', { method: 'DELETE' })
  },
  /** FR-2.3 (Should): List a document's tags, newest first. */
  async listTags(documentId: UUID): Promise<DocumentTag[]> {
    const result = await requestVersionControl(`/tags?documentId=${encodeURIComponent(documentId)}`, 'load tags')
    return Array.isArray(result) && result.every(isTag) ? result : invalidResponse()
  },
  /** FR-2.3 (Should): Tag a version with a name, such as "v2.0 approved"; names are unique in the document. */
  async createTag(documentId: UUID, commitId: UUID, name: string): Promise<DocumentTag> {
    const result = await requestVersionControl('/tags', 'tag version', jsonBody('POST', { documentId, commitId, name }))
    return isTag(result) ? result : invalidResponse()
  },
  /** FR-2.3 (Should): Remove a tag; the version itself is unchanged. */
  async deleteTag(tagId: UUID): Promise<void> {
    await requestVersionControl(`/tags?tagId=${encodeURIComponent(tagId)}`, 'remove tag', { method: 'DELETE' })
  },
  /** FR-2.4 (Must), FR-3.5 (Must): Get a branch's commit history, newest first, with authors and rationales. */
  async getCommitHistory(
    documentId: UUID,
    branchId: UUID | null,
    limit?: number,
    filter: HistoryFilter = {},
  ): Promise<CommitHistory> {
    const query = new URLSearchParams({ documentId })
    if (branchId) {
      query.set('branchId', branchId)
    }
    if (limit) {
      query.set('limit', String(limit))
    }
    const values: [string, string | null | undefined][] = [
      ['authorId', filter.authorId],
      ['since', filter.since],
      ['until', filter.until],
      ['madeOnBranchId', filter.madeOnBranchId],
      ['tag', filter.tag?.trim()],
      ['query', filter.query?.trim()],
    ]
    for (const [name, value] of values) {
      if (value) {
        query.set(name, value)
      }
    }
    if (filter.taggedOnly) {
      query.set('taggedOnly', 'true')
    }
    const result = await requestVersionControl(`/commits/history?${query.toString()}`, 'load history')
    return isHistory(result) ? result : invalidResponse()
  },
  /** FR-2.4 (Must): Get a document version. Use documentService.getDocumentContent with a commitId. */
  getVersion: (): void => undefined,
  /**
   * FR-2.5 (Must): Restore an earlier version as a new commit on the branch. `baseCommitId` is the branch head
   * the user saw, so a restore never silently replaces newer work.
   */
  async restoreVersion(input: {
    branchId: UUID
    commitId: UUID
    baseCommitId: UUID | null
    rationale: string
  }): Promise<CommitSummary> {
    const result = await requestVersionControl('/versions/restore', 'restore version', jsonBody('POST', input))
    return isCommit(result) ? result : invalidResponse()
  },
  /** FR-2.6 (Must): Get the approved version, with who saved and who approved it. */
  async getApprovedVersion(documentId: UUID): Promise<ApprovedVersion> {
    const result = await requestVersionControl(
      `/versions/approved?documentId=${encodeURIComponent(documentId)}`, 'load the approved version')
    return isApprovedVersion(result) ? result : invalidResponse()
  },
  /**
   * FR-2.6 (Must): Make a version the approved version, replacing the previous one. `expectedApprovedCommitId`
   * is the approved version the user saw, so a newer approval is never silently replaced.
   */
  async setApprovedVersion(
    documentId: UUID,
    commitId: UUID,
    expectedApprovedCommitId: UUID | null,
  ): Promise<ApprovedVersion> {
    const result = await requestVersionControl('/versions/approved', 'set the approved version',
      jsonBody('PUT', { documentId, commitId, expectedApprovedCommitId }))
    return isApprovedVersion(result) ? result : invalidResponse()
  },
  /** FR-2.6 (Must): Check that exactly one version is marked approved. */
  async assertSingleApprovedVersion(documentId: UUID): Promise<ApprovedVersionCheck> {
    const result = await requestVersionControl(
      `/versions/approved/assert?documentId=${encodeURIComponent(documentId)}`, 'check the approved version', { method: 'POST' })
    return isApprovedCheck(result) ? result : invalidResponse()
  },
  /** FR-2.7 (Should): Get the warning to show with a version; null when it is the approved version. */
  async getNonApprovedWarning(documentId: UUID, commitId: UUID | null): Promise<NonApprovedWarning> {
    const query = new URLSearchParams({ documentId })
    if (commitId) {
      query.set('commitId', commitId)
    }
    const result = await requestVersionControl(`/versions/non-approved-warning?${query.toString()}`, 'load the version warning')
    return isWarning(result) ? result : invalidResponse()
  },
  /** FR-3.1 (Must): Validate commit rationale. */
  validateCommitRationale: (): void => undefined,
  /** FR-3.2 (Must): Record commit timestamp. */
  recordCommitTimestamp: (): void => undefined,
  /** FR-3.2 (Must): Ensure commit history is immutable. */
  assertHistoryImmutable: (): void => undefined,
  /**
   * FR-3.3 (Must), FR-3.4 (Should): Compare two versions side by side at paragraph and clause level, with each change
   * classified and attributed. With `changesOnly`, unchanged blocks are left out.
   */
  async compareVersions(documentId: UUID, fromCommitId: UUID, toCommitId: UUID, changesOnly = false): Promise<VersionComparison> {
    const query = new URLSearchParams({ documentId, fromCommitId, toCommitId, changesOnly: String(changesOnly) })
    const result = await requestVersionControl(`/versions/compare?${query.toString()}`, 'compare versions')
    return isComparison(result) ? result : invalidResponse()
  },
  /** FR-3.4 (Should): Classify the changes between two versions; the same as compareVersions with changesOnly. */
  classifyChanges(documentId: UUID, fromCommitId: UUID, toCommitId: UUID): Promise<VersionComparison> {
    return versionControlService.compareVersions(documentId, fromCommitId, toCommitId, true)
  },
  /** FR-3.5 (Must): Get history with author and rationale. getCommitHistory includes both. */
  getHistoryWithAttribution: (): void => undefined,
  /** FR-3.6 (Could): Filter the history by author, date range, branch, tag or text; getCommitHistory with a filter. */
  filterHistory(documentId: UUID, branchId: UUID | null, filter: HistoryFilter, limit?: number): Promise<CommitHistory> {
    return versionControlService.getCommitHistory(documentId, branchId, limit, filter)
  },
}

export default versionControlService
