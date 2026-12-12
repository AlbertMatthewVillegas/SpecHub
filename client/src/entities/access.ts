import type { AccessRequestStatus, ISODateString, Permission, Role, UUID } from "./common";

/* ───────────── Identity & access (Feature 8) ───────────── */

export interface User {
  id: UUID;
  googleSubjectId: string; // verified Google identity (NFR-SEC.1)
  email: string; // Google account email (FR-8.2)
  displayName: string;
  avatarUrl?: string;
  isActive: boolean;
  createdAt: ISODateString;
  lastLoginAt?: ISODateString;
}

export interface Group {
  id: UUID;
  documentId: UUID;
  name: string;
  description?: string;
  createdById: UUID; // User
  createdAt: ISODateString;
  role: Role | null; // the role its members get on the document (FR-8.4)
}

export interface GroupUser {
  id: UUID;
  email: string;
  displayName: string;
}

export interface GroupMember {
  userId: UUID;
  email: string;
  displayName: string;
  addedById: UUID;
  addedAt: ISODateString;
}

/** User ↔ Group (many-to-many). [inferred join] */
export interface GroupMembership {
  id: UUID;
  groupId: UUID;
  userId: UUID;
  addedById: UUID;
  addedAt: ISODateString;
}

/** Grants a role on a document to a user OR a group (FR-8.4). */
export interface DocumentRoleAssignment {
  id: UUID;
  documentId: UUID;
  role: Role;
  userId?: UUID; // exactly one of userId / groupId
  groupId?: UUID;
  grantedById: UUID;
  grantedAt: ISODateString;
}

export interface DocumentAccessUser {
  userId: UUID;
  email: string;
  displayName: string;
  roles: Role[];
  assignedRoles: Role[];
  permissions: Permission[];
  isOwner: boolean;
}

/** A user's request for a role on a document, decided by its owner (FR-8.10). */
export interface AccessRequest {
  id: UUID;
  documentId: UUID;
  requesterId: UUID;
  requesterEmail: string | null;
  requesterName: string | null;
  requestedRole: Role;
  status: AccessRequestStatus;
  createdAt: ISODateString;
  decidedAt: ISODateString | null;
}

/** Whether the current user can open a document, and their newest request for it. */
export interface OwnAccess {
  hasAccess: boolean;
  request: AccessRequest | null;
}

/** Role → permitted actions. [inferred] backs FR-6.7 / FR-8.5 / FR-8.11. */
export interface RolePermission {
  role: Role;
  permission: Permission;
}
