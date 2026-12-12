import type { UUID } from '../entities/common'
import { apiFetch } from './apiClient'
import authService from './authservice'

/** One open editor in a co-editing session. */
export interface Collaborator {
  /** The editor's Yjs client id, which its edits and cursor carry. */
  clientId: number
  userId: UUID
  name: string
  /** An index, distinct among the editors present. */
  color: number
}

export interface JoinSessionInput {
  documentId: UUID
  branchId: UUID
  clientId: number
  baseCommitId: UUID | null
  /** The session to return to after a lost connection; null when joining afresh. */
  sessionId: UUID | null
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')

/** A refused request, with the HTTP status so callers can tell it from a lost connection. */
export class CollaborationRequestError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.name = 'CollaborationRequestError'
    this.status = status
  }
}

async function requestCollaboration(path: string, init?: RequestInit): Promise<unknown> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new CollaborationRequestError(401, 'Your session has expired. Please log in again.')
  }
  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${token}`)
  const response = await apiFetch(`${apiBaseUrl}/api/collaboration${path}`, { ...init, headers })
  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
      throw new CollaborationRequestError(401, 'Your session has expired. Please log in again.')
    }
    throw new CollaborationRequestError(response.status, response.status === 403
      ? 'You no longer have permission to edit this document.'
      : response.status === 404
        ? 'This document or branch is no longer available to you.'
        : 'Unable to join the co-editing session.')
  }
  return response.json()
}

export function isCollaborator(value: unknown): value is Collaborator {
  return typeof value === 'object' && value !== null
    && 'clientId' in value && typeof value.clientId === 'number'
    && 'userId' in value && typeof value.userId === 'string'
    && 'name' in value && typeof value.name === 'string'
    && 'color' in value && typeof value.color === 'number'
}

const collaborationService = {
  /** FR-1.2 (Must): Join a real-time co-editing session. Resolves to the WebSocket address, which works once. */
  async joinCoEditingSession(input: JoinSessionInput): Promise<string> {
    const result = await requestCollaboration('/sessions/join', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(input),
    })
    if (typeof result !== 'object' || result === null || !('ticket' in result) || typeof result.ticket !== 'string') {
      throw new Error('The server returned an invalid response.')
    }
    return `${apiBaseUrl.replace(/^http/, 'ws')}/api/collaboration/socket?ticket=${encodeURIComponent(result.ticket)}`
  },
  /** FR-1.2 (Must): Get collaborator presence: the editors open on a branch now. */
  async getPresence(documentId: UUID, branchId: UUID): Promise<Collaborator[]> {
    const query = new URLSearchParams({ documentId, branchId })
    const result = await requestCollaboration(`/presence?${query}`)
    if (!Array.isArray(result) || !result.every(isCollaborator)) {
      throw new Error('The server returned an invalid response.')
    }
    return result
  },
}

export default collaborationService
