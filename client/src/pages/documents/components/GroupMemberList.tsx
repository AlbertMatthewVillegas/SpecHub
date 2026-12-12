import type { DocumentAccessUser, GroupMember } from '../../../entities/access'
import type { Role } from '../../../entities/common'
import GroupMemberItem from './GroupMemberItem'

type GroupMemberDisplay = Pick<GroupMember, 'userId' | 'email' | 'displayName'> & {
  roles: DocumentAccessUser['roles']
  assignedRoles: DocumentAccessUser['assignedRoles']
  permissions: DocumentAccessUser['permissions']
  isOwner: boolean
  groupMember: GroupMember | null
}

type GroupMemberListProps = {
  members: GroupMember[]
  documentUsers: DocumentAccessUser[]
  loadError: string
  canRemove: boolean
  canManageRoles: boolean
  roleChangeUserId: string | null
  roleDraft: RoleDraft
  isUpdatingRole: boolean
  roleError: string
  isLoading: boolean
  pendingUserId: string | null
  onRoleDraftChange: (role: RoleDraft) => void
  onStartRoleChange: (userId: string) => void
  onCancelRoleChange: () => void
  onSaveRoleChange: (userId: string, role: Role | null) => void
  onRemove: (member: GroupMember) => void
}

type RoleDraft = DocumentAccessUser['roles'][number] | ''

function GroupMemberList({
  members,
  documentUsers,
  loadError,
  canRemove,
  canManageRoles,
  roleChangeUserId,
  roleDraft,
  isUpdatingRole,
  roleError,
  isLoading,
  pendingUserId,
  onRoleDraftChange,
  onStartRoleChange,
  onCancelRoleChange,
  onSaveRoleChange,
  onRemove,
}: GroupMemberListProps) {
  if (loadError) {
    return <p className="mt-3 text-sm text-red-700" role="alert">{loadError}</p>
  }
  if (isLoading) {
    return <p className="mt-3 text-sm text-[#77747b]">Loading group members...</p>
  }
  const documentUsersById = new Map(documentUsers.map((user) => [user.userId, user]))
  const displayMembers: GroupMemberDisplay[] = members.map((member) => {
    const access = documentUsersById.get(member.userId)
    return {
      userId: member.userId,
      email: member.email,
      displayName: member.displayName,
      roles: access?.roles ?? [],
      assignedRoles: access?.assignedRoles ?? [],
      permissions: access?.permissions ?? [],
      isOwner: access?.isOwner ?? false,
      groupMember: member,
    }
  })
  const owner = documentUsers.find((user) => user.isOwner)
  if (owner && !members.some((member) => member.userId === owner.userId)) {
    displayMembers.push({
      userId: owner.userId,
      email: owner.email,
      displayName: owner.displayName,
      roles: owner.roles,
      assignedRoles: owner.assignedRoles,
      permissions: owner.permissions,
      isOwner: true,
      groupMember: null,
    })
  }
  if (displayMembers.length === 0) {
    return <p className="mt-3 text-sm text-[#77747b]">No members in this group yet.</p>
  }
  return (
    <ul className="mt-3 divide-y divide-[#efedf0]">
      {displayMembers.map((member) => (
        <GroupMemberItem
          canRemove={canRemove}
          canManageRoles={canManageRoles}
          isChangingRole={roleChangeUserId === member.userId}
          isSavingRole={isUpdatingRole}
          isPending={pendingUserId === member.userId}
          key={member.userId}
          member={member}
          onCancelRoleChange={onCancelRoleChange}
          onRemove={onRemove}
          onRoleDraftChange={onRoleDraftChange}
          onSaveRoleChange={(role) => onSaveRoleChange(member.userId, role)}
          onStartRoleChange={() => onStartRoleChange(member.userId)}
          roleDraft={roleDraft}
          roleError={roleChangeUserId === member.userId ? roleError : ''}
        />
      ))}
    </ul>
  )
}

export default GroupMemberList
