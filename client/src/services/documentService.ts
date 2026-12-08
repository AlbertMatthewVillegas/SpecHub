import authService from './authservice'

export interface DocumentSummary {
  id: string
  ownerId: string
  title: string
  description: string
  createdAt: string
  updatedAt: string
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

function getRequestError(status: number, action: string) {
  if (status === 401) {
    return 'Your session has expired. Please log in again.'
  }
  if (status === 400) {
    return 'Please provide a valid document title and description.'
  }
  return `Unable to ${action}. Please try again.`
}

async function requestDocuments(path: string, action: string, init?: RequestInit): Promise<Response> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new Error('Your session has expired. Please log in again.')
  }

  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${token}`)
  const response = await fetch(`${apiBaseUrl}/api/documents${path}`, { ...init, headers })

  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
    }
    throw new Error(getRequestError(response.status, action))
  }
  return response
}

async function parseDocumentResponse(response: Response): Promise<DocumentSummary> {
  const result: unknown = await response.json()
  if (!isDocumentSummary(result)) {
    throw new Error('The server returned an invalid document response.')
  }
  return result
}

const documentService = {
  async getDocuments(): Promise<DocumentSummary[]> {
    const response = await requestDocuments('', 'load documents')
    const result: unknown = await response.json()
    if (!Array.isArray(result) || !result.every(isDocumentSummary)) {
      throw new Error('The server returned an invalid documents response.')
    }
    return result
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
  /** FR-1.1 (Must): Update document blocks. */
  updateDocumentBlocks: (): void => undefined,
  /** FR-1.1 (Must): Renumber document clauses. */
  renumberClauses: (): void => undefined,
  /** FR-1.3 (Should): Add a comment anchored to text. */
  addComment: (): void => undefined,
  /** FR-1.3 (Should): Reply to a comment. */
  replyToComment: (): void => undefined,
  /** FR-1.3 (Should): Resolve a comment. */
  resolveComment: (): void => undefined,
  /** FR-1.4 (Must): Autosave a draft. */
  autosaveDraft: (): void => undefined,
  /** FR-1.4 (Must): Recover an unsaved draft. */
  recoverUnsavedDraft: (): void => undefined,
  /** FR-1.5 (Should): Import a DOCX or Markdown document. */
  importDocument: (): void => undefined,
  /** FR-1.6 (Must): Export a document. */
  exportDocument: (): void => undefined,
}

export default documentService
