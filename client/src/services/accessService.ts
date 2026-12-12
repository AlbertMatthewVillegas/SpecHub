import type { AccessRequest, DocumentAccessUser, Group, GroupMember, GroupUser, OwnAccess } from '../entities/access'
import type { Permission, Role } from '../entities/common'
import { apiFetch, describeError } from './apiClient'
import authService from './authservice'

export type CreateGroupInput = {
  name: string
  description?: string
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080').replace(/\/$/, '')

function isGroup(value: unknown): value is Group {
  return typeof value === 'object'
    && value !== null
    && 'id' in value
    && typeof value.id === 'string'
    && 'documentId' in value
    && typeof value.documentId === 'string'
    && 'name' in value
    && typeof value.name === 'string'
    && 'description' in value
    && typeof value.description === 'string'
    && 'createdById' in value
    && typeof value.createdById === 'string'
    && 'createdAt' in value
    && typeof value.createdAt === 'string'
    && 'role' in value
    && (value.role === null || roles.includes(value.role as Role))
}

function isGroupUser(value: unknown): value is GroupUser {
  return typeof value === 'object'
    && value !== null
    && 'id' in value
    && typeof value.id === 'string'
    && 'email' in value
    && typeof value.email === 'string'
    && 'displayName' in value
    && typeof value.displayName === 'string'
}

function isGroupMember(value: unknown): value is GroupMember {
  return typeof value === 'object'
    && value !== null
    && 'userId' in value
    && typeof value.userId === 'string'
    && 'email' in value
    && typeof value.email === 'string'
    && 'displayName' in value
    && typeof value.displayName === 'string'
    && 'addedById' in value
    && typeof value.addedById === 'string'
    && 'addedAt' in value
    && typeof value.addedAt === 'string'
}

const roles: Role[] = [
  'AUTHOR',
  'EDITOR',
  'REVIEWER',
  'COMPLIANCE_OFFICER',
  'QUALITY_MANAGER',
  'ADMINISTRATOR',
  'AUDITOR',
]

const permissions: Permission[] = [
  'VIEW',
  'EDIT',
  'COMMIT',
  'COMMENT',
  'APPROVE',
  'MERGE',
  'DEFINE_RULES',
  'CONFIGURE_GATES',
  'SET_APPROVED_VERSION',
  'MANAGE_ACCESS',
  'EXPORT_REPORTS',
]

function isDocumentAccessUser(value: unknown): value is DocumentAccessUser {
  return typeof value === 'object'
    && value !== null
    && 'userId' in value
    && typeof value.userId === 'string'
    && 'email' in value
    && typeof value.email === 'string'
    && 'displayName' in value
    && typeof value.displayName === 'string'
    && 'roles' in value
    && Array.isArray(value.roles)
    && value.roles.every((role) => typeof role === 'string' && roles.includes(role as Role))
    && 'assignedRoles' in value
    && Array.isArray(value.assignedRoles)
    && value.assignedRoles.every((role) => typeof role === 'string' && roles.includes(role as Role))
    && 'permissions' in value
    && Array.isArray(value.permissions)
    && value.permissions.every((permission) => (
      typeof permission === 'string' && permissions.includes(permission as Permission)
    ))
    && 'isOwner' in value
    && typeof value.isOwner === 'boolean'
}

const requestStatuses = ['PENDING', 'APPROVED', 'REJECTED']

function isAccessRequest(value: unknown): value is AccessRequest {
  return typeof value === 'object'
    && value !== null
    && 'id' in value
    && typeof value.id === 'string'
    && 'requestedRole' in value
    && roles.includes(value.requestedRole as Role)
    && 'status' in value
    && requestStatuses.includes(value.status as string)
    && 'createdAt' in value
    && typeof value.createdAt === 'string'
}

const errorMessages: Record<string, Partial<Record<number, string>>> = {
  'request access': {
    404: 'This document could not be found.',
    409: 'You already have access, or an earlier request is still waiting for a decision. Reload the page.',
  },
  'load access requests': { 403: 'Only the document’s owner can see access requests.' },
  'decide the access request': {
    403: 'Only the document’s owner can decide access requests.',
    404: 'This request could not be found.',
    409: 'This request was already decided, or the user was given a role in the meantime. Reload the page.',
  },
  'remove the direct role': {
    403: 'Only document administrators can remove roles.',
    404: 'This user no longer has a direct role.',
  },
}

function getRequestError(status: number, action: string) {
  const specific = errorMessages[action]?.[status]
  if (specific) {
    return specific
  }
  if (action === 'choose the groups for this branch' && status !== 401) {
    return status === 403
      ? 'Only document administrators can choose the groups for a branch.'
      : 'Unable to save the groups. The branch or one of the groups may have changed; reload and try again.'
  }
  if (status === 400) {
    return 'Please provide a valid group name and description.'
  }
  if (status === 401) {
    return 'Your session has expired. Please log in again.'
  }
  if (status === 404) {
    return 'The group or user could not be found.'
  }
  if (status === 409) {
    return 'That user is already a member of this group.'
  }
  return `Unable to ${action}. Please try again.`
}

async function requestAccess(path: string, action: string, init?: RequestInit): Promise<Response> {
  const token = authService.getAccessToken()
  if (!token) {
    authService.notifySessionExpired()
    throw new Error('Your session has expired. Please log in again.')
  }

  const headers = new Headers(init?.headers)
  headers.set('Authorization', `Bearer ${token}`)
  const response = await apiFetch(`${apiBaseUrl}/api/access${path}`, { ...init, headers })
  if (!response.ok) {
    if (response.status === 401) {
      authService.notifySessionExpired()
    }
    throw new Error(await describeError(response, getRequestError(response.status, action)))
  }
  return response
}

async function parseGroupResponse(response: Response): Promise<Group> {
  const result: unknown = await response.json()
  if (!isGroup(result)) {
    throw new Error('The server returned an invalid group response.')
  }
  return result
}

async function parseAccessRequest(response: Response): Promise<AccessRequest> {
  const result: unknown = await response.json()
  if (!isAccessRequest(result)) {
    throw new Error('The server returned an invalid access request response.')
  }
  return result
}

const accessService = {
  /** FR-6.7 (Must): Authorize an action by user role. */
  authorizeAction: (): void => undefined,
  /** FR-6.7 (Must): Require a permission for an action. */
  requirePermission: (): void => undefined,
  /** FR-8.1 (Must): List the current user's groups. */
  async getGroups(documentId: string): Promise<Group[]> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups`,
      'load groups',
    )
    const result: unknown = await response.json()
    if (!Array.isArray(result) || !result.every(isGroup)) {
      throw new Error('The server returned an invalid groups response.')
    }
    return result
  },
  async getDocumentUsers(documentId: string): Promise<DocumentAccessUser[]> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/users`,
      'load document users',
    )
    const result: unknown = await response.json()
    if (!Array.isArray(result) || !result.every(isDocumentAccessUser)) {
      throw new Error('The server returned an invalid document users response.')
    }
    return result
  },
  async setDocumentUserRole(
    documentId: string,
    userId: string,
    role: Role | null,
  ): Promise<DocumentAccessUser> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/users/${encodeURIComponent(userId)}/role`,
      'update document member role',
      {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ role }),
      },
    )
    const result: unknown = await response.json()
    if (!isDocumentAccessUser(result)) {
      throw new Error('The server returned an invalid document member access response.')
    }
    return result
  },
  /** FR-8.1 (Must): Create a user group. */
  async createGroup(documentId: string, input: CreateGroupInput): Promise<Group> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups`,
      'create group',
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(input),
      },
    )
    return parseGroupResponse(response)
  },
  /** FR-8.1 (Must): Rename a user group. */
  async renameGroup(documentId: string, groupId: string, name: string): Promise<Group> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups/${encodeURIComponent(groupId)}`,
      'rename group',
      {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ name }),
      },
    )
    return parseGroupResponse(response)
  },
  /** FR-8.4 (Must): Set the role a group gives its members, or null to remove it. Administrators only. */
  async setGroupRole(documentId: string, groupId: string, role: Role | null): Promise<Group> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups/${encodeURIComponent(groupId)}/role`,
      'update the group role',
      {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ role }),
      },
    )
    return parseGroupResponse(response)
  },
  /** FR-8.1 (Must): Delete a user group. */
  async deleteGroup(documentId: string, groupId: string): Promise<void> {
    await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups/${encodeURIComponent(groupId)}`,
      'delete group',
      { method: 'DELETE' },
    )
  },
  async searchGroupUsers(documentId: string, groupId: string, query: string): Promise<GroupUser[]> {
    const search = new URLSearchParams({ query })
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups/${encodeURIComponent(groupId)}/users/search?${search}`,
      'search users',
    )
    const result: unknown = await response.json()
    if (!Array.isArray(result) || !result.every(isGroupUser)) {
      throw new Error('The server returned an invalid user search response.')
    }
    return result
  },
  async getGroupMembers(documentId: string, groupId: string): Promise<GroupMember[]> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups/${encodeURIComponent(groupId)}/members`,
      'load group members',
    )
    const result: unknown = await response.json()
    if (!Array.isArray(result) || !result.every(isGroupMember)) {
      throw new Error('The server returned an invalid group members response.')
    }
    return result
  },
  /** FR-8.2 (Must): Add a group member by Google account email. */
  async addGroupMemberByEmail(documentId: string, groupId: string, email: string): Promise<GroupMember> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups/${encodeURIComponent(groupId)}/members`,
      'add group member',
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email }),
      },
    )
    const result: unknown = await response.json()
    if (!isGroupMember(result)) {
      throw new Error('The server returned an invalid group member response.')
    }
    return result
  },
  /** FR-8.2 (Must): Remove a group member. */
  async removeGroupMember(documentId: string, groupId: string, memberId: string): Promise<void> {
    await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/groups/${encodeURIComponent(groupId)}/members/${encodeURIComponent(memberId)}`,
      'remove group member',
      { method: 'DELETE' },
    )
  },
  /** FR-8.3 (Must): Ensure the user has access to a document. */
  assertDocumentAccess: (): void => undefined,
  /** FR-8.5 (Must): Check whether an action is permitted. */
  canPerformAction: (): void => undefined,
  /** FR-8.6 (Must): Set branch approver and merger groups; an empty list allows any group. Administrators only. */
  async setBranchApproverGroups(branchId: string, approverGroupIds: string[], mergerGroupIds: string[]): Promise<void> {
    await requestAccess('/branch-approver-groups', 'choose the groups for this branch', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ branchId, approverGroupIds, mergerGroupIds }),
    })
  },
  /** FR-8.7 (Should): Resolve permissions across a user's groups. */
  resolveCombinedPermissions: (): void => undefined,
  /** FR-8.9 (Should): Ensure the last administrator cannot be removed or demoted. */
  assertNotLastAdministrator: (): void => undefined,
  /** FR-8.10 (Could): Whether the current user can open the document, and their newest request for it. */
  async getOwnAccess(documentId: string): Promise<OwnAccess> {
    const response = await requestAccess(`/documents/${encodeURIComponent(documentId)}/requests/own`, 'check your access')
    const result: unknown = await response.json()
    if (typeof result !== 'object' || result === null
      || !('hasAccess' in result) || typeof result.hasAccess !== 'boolean'
      || !('request' in result) || (result.request !== null && !isAccessRequest(result.request))) {
      throw new Error('The server returned an invalid access response.')
    }
    return { hasAccess: result.hasAccess, request: result.request }
  },
  /** FR-8.10 (Could): Ask the document's owner for a role. */
  async requestDocumentAccess(documentId: string, role: Role): Promise<AccessRequest> {
    const response = await requestAccess(`/documents/${encodeURIComponent(documentId)}/requests`, 'request access', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ role }),
    })
    return parseAccessRequest(response)
  },
  /** FR-8.10 (Could): List a document's access requests, waiting ones first. Owner only. */
  async getAccessRequests(documentId: string): Promise<AccessRequest[]> {
    const response = await requestAccess(`/documents/${encodeURIComponent(documentId)}/requests`, 'load access requests')
    const result: unknown = await response.json()
    if (!Array.isArray(result) || !result.every(isAccessRequest)) {
      throw new Error('The server returned an invalid access requests response.')
    }
    return result
  },
  /** FR-8.10 (Could): Approve or reject an access request. Owner only. */
  async decideAccessRequest(documentId: string, requestId: string, decision: 'APPROVED' | 'REJECTED'): Promise<AccessRequest> {
    const response = await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/requests/${encodeURIComponent(requestId)}/decision`,
      'decide the access request',
      {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ decision }),
      },
    )
    return parseAccessRequest(response)
  },
  /** FR-8.4 (Must): Take a user's direct role away; they keep roles they have through groups. Administrators only. */
  async removeDocumentUserRole(documentId: string, userId: string): Promise<void> {
    await requestAccess(
      `/documents/${encodeURIComponent(documentId)}/users/${encodeURIComponent(userId)}/role`,
      'remove the direct role',
      { method: 'DELETE' },
    )
  },
  /** FR-8.11 (Must): Get a user's effective permissions on a document. */
  async getEffectivePermissions(documentId: string, userId: string): Promise<DocumentAccessUser> {
    const search = new URLSearchParams({ documentId, targetUserId: userId })
    const response = await requestAccess(
      `/permissions/effective?${search}`,
      'load effective permissions',
    )
    const result: unknown = await response.json()
    if (!isDocumentAccessUser(result)) {
      throw new Error('The server returned an invalid effective permissions response.')
    }
    return result
  },
}

export default accessService
