import type { DocumentBlockType, UUID } from '../entities/common'
import { apiFetch, describeError, isPage, type Page } from './apiClient'
import authService from './authservice'

export interface DocumentSummary {
  id: string
  ownerId: string
  title: string
  description: string
  createdAt: string
  updatedAt: string
}

/** One block of editor content, in document order (FR-1.1). */
export interface DocumentBlockInput {
  type: DocumentBlockType
  text: string
  clauseNumber: string | null
  depth: number | null
  /** The editor's serialized node for the block, so the editor can rebuild it exactly. */
  editor: Record<string, unknown> | null
}

export interface DocumentBlockItem extends DocumentBlockInput {
  id: UUID
  position: number
}

export interface DocumentContent {
  document: DocumentSummary & { defaultBranchId: UUID }
  branchId: UUID
  branchName: string
  /** The branch's current head, which new versions are based on. */
  headCommitId: UUID | null
  /** The commit shown: the head, or an earlier version when one was asked for. */
  commitId: UUID | null
  approvedCommitId: UUID | null
  isApprovedVersion: boolean
  /** FR-2.7: the warning to show with this version; null when it is the approved version. */
  warning: string | null
  /** The current user's permissions on the document, such as COMMIT or SET_APPROVED_VERSION. */
  permissions: string[]
  blocks: DocumentBlockItem[]
}

export interface DocumentComment {
  id: UUID
  documentId: UUID
  commitId: UUID | null
  blockId: UUID | null
  anchorStart: number | null
  anchorEnd: number | null
  anchorText: string | null
  parentCommentId: UUID | null
  authorId: UUID
  authorName: string | null
  body: string
  resolved: boolean
  resolvedById: UUID | null
  resolvedAt: string | null
  createdAt: string
}

export interface CreateCommentInput {
  commitId: UUID | null
  blockId: UUID | null
  anchorStart: number | null
  anchorEnd: number | null
  anchorText: string | null
  body: string
}

export interface DocumentDraft {
  id: UUID
  documentId: UUID
  branchId: UUID
  baseCommitId: UUID | null
  /** The branch has moved past the version the draft was edited from. */
  isStale: boolean
  state: string | null
  savedAt: string
}

export type DocumentImportFormat = 'DOCX' | 'MARKDOWN'
export type DocumentExportFormat = 'DOCX' | 'PDF' | 'MARKDOWN'

export interface ImportExportRecordItem {
  id: UUID
  documentId: UUID
  commitId: UUID | null
  userId: UUID
  direction: 'IMPORT' | 'EXPORT'
  format: DocumentImportFormat | DocumentExportFormat
  fileName: string | null
  isApprovedVersion: boolean
  createdAt: string
}

export interface DocumentExport {
  record: ImportExportRecordItem
  /** Set when the exported version is not the approved version (FR-2.7). */
  warning: string | null
  fileName: string
  contentType: string
  /** Base64 file content; null for DOCX, which the editor renders. */
  content: string | null
}

export interface CreateDocumentInput {
  title: string
  description: string
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')

function isDocumentSummary(value: unknown): value is DocumentSummary {
  return typeof value === 'object'
    && value !== null
    && 'id' in value
    && typeof value.id === 'string'
    && 'ownerId' in value
    && typeof value.ownerId === 'string'
    && 'title' in value
    && typeof value.title === 'string'
    && 'description' in value
    && typeof value.description === 'string'
    && 'createdAt' in value
    && typeof value.createdAt === 'string'
    && 'updatedAt' in value
    && typeof value.updatedAt === 'string'
}

const errorMessages: Record<string, Partial<Record<number, string>>> = {
  'create document': { 400: 'Please provide a valid document title and description.' },
  'delete document': { 403: 'Only the document’s owner can delete it.' },
  'save document': {
    400: 'This version could not be saved. Check the change description and try again.',
    409: 'Someone saved a newer version of this document. Your changes are kept as a draft; reload to see the latest version.',
    423: 'This branch is protected. Create a branch from the branch menu, keeping your unsaved changes, save there, and then propose the changes.',
  },
  'import document': {
    400: 'This file could not be imported.',
    409: 'Someone saved a newer version of this document. Reload before importing.',
    423: 'This branch is protected. Create another branch from the branch menu and import the file there.',
  },
  'renumber clauses': {
    409: 'Someone saved a newer version of this document. Reload before renumbering.',
    423: 'This branch is protected. Create another branch from the branch menu and renumber the clauses there.',
  },
  'load version': { 404: 'This version or branch could not be found.' },
  'add comment': { 400: 'The comment could not be added. Check its text and try again.' },
  'reply to comment': { 400: 'The reply could not be added. Check its text and try again.' },
  'autosave draft': { 400: 'Your draft could not be autosaved.' },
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

/** A failed request, with the HTTP status so callers can react to conflicts. */
export class DocumentRequestError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.name = 'DocumentRequestError'
    this.status = status
  }
}

export async function requestDocuments(path: string, action: string, init?: RequestInit): Promise<Response> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new Error('Your session has expired. Please log in again.')
  }

  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${token}`)
  const response = await apiFetch(`${apiBaseUrl}/api/documents${path}`, { ...init, headers })

  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
    }
    throw new DocumentRequestError(response.status, await describeError(response, getRequestError(response.status, action)))
  }
  return response
}

export function jsonRequest(method: string, body?: unknown): RequestInit {
  return body === undefined
    ? { method }
    : { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

const blockTypes = new Set(['HEADING', 'CLAUSE', 'PARAGRAPH', 'TABLE'])

function isBlock(value: unknown): value is DocumentBlockItem {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.type === 'string'
    && blockTypes.has(value.type)
    && typeof value.position === 'number'
    && typeof value.text === 'string'
    && (value.clauseNumber === null || typeof value.clauseNumber === 'string')
    && (value.depth === null || typeof value.depth === 'number')
    && (value.editor === null || isRecord(value.editor))
}

function isContent(value: unknown): value is DocumentContent {
  return isRecord(value)
    && isDocumentSummary(value.document)
    && typeof value.branchId === 'string'
    && typeof value.branchName === 'string'
    && (value.headCommitId === null || typeof value.headCommitId === 'string')
    && (value.commitId === null || typeof value.commitId === 'string')
    && (value.approvedCommitId === null || typeof value.approvedCommitId === 'string')
    && typeof value.isApprovedVersion === 'boolean'
    && (value.warning === null || typeof value.warning === 'string')
    && Array.isArray(value.permissions)
    && value.permissions.every((permission) => typeof permission === 'string')
    && Array.isArray(value.blocks)
    && value.blocks.every(isBlock)
}

function isComment(value: unknown): value is DocumentComment {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.documentId === 'string'
    && (value.parentCommentId === null || typeof value.parentCommentId === 'string')
    && (value.blockId === null || typeof value.blockId === 'string')
    && (value.anchorStart === null || typeof value.anchorStart === 'number')
    && (value.anchorEnd === null || typeof value.anchorEnd === 'number')
    && (value.anchorText === null || typeof value.anchorText === 'string')
    && typeof value.authorId === 'string'
    && (value.authorName === null || typeof value.authorName === 'string')
    && typeof value.body === 'string'
    && typeof value.resolved === 'boolean'
    && typeof value.createdAt === 'string'
}

function isDraft(value: unknown): value is DocumentDraft {
  return isRecord(value)
    && typeof value.id === 'string'
    && typeof value.branchId === 'string'
    && (value.baseCommitId === null || typeof value.baseCommitId === 'string')
    && typeof value.isStale === 'boolean'
    && (value.state === null || typeof value.state === 'string')
    && typeof value.savedAt === 'string'
}

function isRecordItem(value: unknown): value is ImportExportRecordItem {
  return isRecord(value)
    && typeof value.id === 'string'
    && (value.direction === 'IMPORT' || value.direction === 'EXPORT')
    && typeof value.format === 'string'
    && typeof value.isApprovedVersion === 'boolean'
}

function isExport(value: unknown): value is DocumentExport {
  return isRecord(value)
    && isRecordItem(value.record)
    && (value.warning === null || typeof value.warning === 'string')
    && typeof value.fileName === 'string'
    && typeof value.contentType === 'string'
    && (value.content === null || typeof value.content === 'string')
}

async function parse<T>(response: Response, guard: (value: unknown) => value is T): Promise<T> {
  const result: unknown = await response.json()
  if (!guard(result)) {
    throw new Error('The server returned an invalid response.')
  }
  return result
}

function documentPath(documentId: UUID, path: string, branchId?: UUID | null) {
  const query = branchId ? `?branchId=${encodeURIComponent(branchId)}` : ''
  return `/${encodeURIComponent(documentId)}${path}${query}`
}

async function parseDocumentResponse(response: Response): Promise<DocumentSummary> {
  const result: unknown = await response.json()
  if (!isDocumentSummary(result)) {
    throw new Error('The server returned an invalid document response.')
  }
  return result
}

const documentService = {
  /** One page of the user's documents, last changed first. */
  async getDocuments(page: number): Promise<Page<DocumentSummary>> {
    const response = await requestDocuments(`?page=${page}`, 'load documents')
    return parse(response, (value): value is Page<DocumentSummary> => isPage(value, isDocumentSummary))
  },
  /** FR-1.1 (Must): Create and edit structured documents. */
  async createDocument(input: CreateDocumentInput): Promise<DocumentSummary> {
    const response = await requestDocuments('/create', 'create document', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(input),
    })
    return parseDocumentResponse(response)
  },
  /** Permanently deletes a document and its history. Only its owner may. */
  async deleteDocument(documentId: UUID): Promise<void> {
    await requestDocuments(documentPath(documentId, ''), 'delete document', { method: 'DELETE' })
  },
  /** FR-1.1 (Must): Get a branch's current content; the default branch when none is given. */
  async getDocumentContent(
    documentId: UUID,
    options: { branchId?: UUID | null, commitId?: UUID | null } = {},
  ): Promise<DocumentContent> {
    const query = new URLSearchParams()
    if (options.branchId) {
      query.set('branchId', options.branchId)
    }
    if (options.commitId) {
      query.set('commitId', options.commitId)
    }
    const search = query.toString() ? `?${query.toString()}` : ''
    const response = await requestDocuments(
      `/${encodeURIComponent(documentId)}/content${search}`, options.commitId ? 'load version' : 'load document')
    return parse(response, isContent)
  },
  /** FR-1.1 (Must): Update document blocks. Saves them as a new version (commit) on the branch. */
  async updateDocumentBlocks(documentId: UUID, input: {
    branchId: UUID
    baseCommitId: UUID | null
    rationale: string
    blocks: DocumentBlockInput[]
    /** The co-editing session the blocks come from (FR-1.2); null when edited alone. */
    collaborationSessionId: UUID | null
  }): Promise<DocumentContent> {
    const response = await requestDocuments(
      documentPath(documentId, '/blocks'), 'save document', jsonRequest('PUT', input))
    return parse(response, isContent)
  },
  /** FR-1.1 (Must): Renumber typed clause numbers on the branch's saved version, as a new version. */
  async renumberClauses(documentId: UUID, input: { branchId: UUID, baseCommitId: UUID | null }) {
    const response = await requestDocuments(
      documentPath(documentId, '/clauses/renumber'), 'renumber clauses', jsonRequest('POST', input))
    return parse(response, (value): value is { changed: boolean, content: DocumentContent } => isRecord(value)
      && typeof value.changed === 'boolean'
      && isContent(value.content))
  },
  /** FR-1.3 (Should): List comments and replies, oldest first. */
  async getComments(documentId: UUID): Promise<DocumentComment[]> {
    const response = await requestDocuments(documentPath(documentId, '/comments'), 'load comments')
    return parse(response, (value): value is DocumentComment[] => Array.isArray(value) && value.every(isComment))
  },
  /** FR-1.3 (Should): Add a comment anchored to text. */
  async addComment(documentId: UUID, input: CreateCommentInput): Promise<DocumentComment> {
    const response = await requestDocuments(
      documentPath(documentId, '/comments'), 'add comment', jsonRequest('POST', input))
    return parse(response, isComment)
  },
  /** FR-1.3 (Should): Reply to a comment. */
  async replyToComment(documentId: UUID, commentId: UUID, body: string): Promise<DocumentComment> {
    const response = await requestDocuments(
      documentPath(documentId, `/comments/${encodeURIComponent(commentId)}/replies`),
      'reply to comment',
      jsonRequest('POST', { body }))
    return parse(response, isComment)
  },
  /** FR-1.3 (Should): Resolve a comment thread, or reopen it. */
  async resolveComment(documentId: UUID, commentId: UUID, resolved = true): Promise<DocumentComment> {
    const response = await requestDocuments(
      documentPath(documentId, `/comments/${encodeURIComponent(commentId)}/resolve`),
      resolved ? 'resolve comment' : 'reopen comment',
      jsonRequest('POST', { resolved }))
    return parse(response, isComment)
  },
  /** FR-1.4 (Must): Autosave a draft. */
  async autosaveDraft(documentId: UUID, input: { branchId: UUID, baseCommitId: UUID | null, state: string }) {
    const response = await requestDocuments(
      documentPath(documentId, '/drafts'), 'autosave draft', jsonRequest('PUT', input))
    return parse(response, isDraft)
  },
  /** FR-1.4 (Must): Recover an unsaved draft. Null when there is none. */
  async recoverUnsavedDraft(documentId: UUID, branchId: UUID): Promise<DocumentDraft | null> {
    const response = await requestDocuments(documentPath(documentId, '/drafts', branchId), 'recover draft')
    if (response.status === 204) {
      return null
    }
    return parse(response, isDraft)
  },
  /** FR-1.4 (Must): Discard the unsaved draft. */
  async discardDraft(documentId: UUID, branchId: UUID): Promise<void> {
    await requestDocuments(documentPath(documentId, '/drafts', branchId), 'discard draft', jsonRequest('DELETE'))
  },
  /** FR-1.5 (Should): Import a DOCX or Markdown document, saved as a new version. */
  async importDocument(documentId: UUID, input: {
    branchId: UUID
    baseCommitId: UUID | null
    format: DocumentImportFormat
    fileName: string
    blocks: DocumentBlockInput[]
    /** The co-editing session the blocks come from (FR-1.2); null when edited alone. */
    collaborationSessionId: UUID | null
  }): Promise<{ content: DocumentContent, record: ImportExportRecordItem }> {
    const response = await requestDocuments(
      documentPath(documentId, '/import'), 'import document', jsonRequest('POST', input))
    return parse(response, (value): value is { content: DocumentContent, record: ImportExportRecordItem } =>
      isRecord(value) && isContent(value.content) && isRecordItem(value.record))
  },
  /** FR-1.6 (Must), FR-2.7 (Should): Export a saved version; carries a warning unless it is the approved one. */
  async exportDocument(documentId: UUID, format: DocumentExportFormat, commitId: UUID | null): Promise<DocumentExport> {
    const response = await requestDocuments(
      documentPath(documentId, '/export'), 'export document', jsonRequest('POST', { format, commitId }))
    return parse(response, isExport)
  },
}

export default documentService
