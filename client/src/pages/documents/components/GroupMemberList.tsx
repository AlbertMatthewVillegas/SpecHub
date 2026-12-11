import type { DocumentAccessUser, GroupMember } from '../../../entities/access'
import GroupMemberItem from './GroupMemberItem'

type GroupMemberDisplay = Pick<GroupMember, 'userId' | 'email' | 'displayName'> & {
  roles: DocumentAccessUser['roles']
  permissions: DocumentAccessUser['permissions']
  isOwner: boolean
  groupMember: GroupMember | null
}

type GroupMemberListProps = {
  members: GroupMember[]
  documentUsers: DocumentAccessUser[]
  loadError: string
  accessError: string
  canRemove: boolean
  isLoading: boolean
  pendingUserId: string | null
  onRemove: (member: GroupMember) => void
}

function GroupMemberList({
  members,
  documentUsers,
  loadError,
  accessError,
  canRemove,
  isLoading,
  pendingUserId,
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
      permissions: owner.permissions,
      isOwner: true,
      groupMember: null,
    })
  }
  if (displayMembers.length === 0) {
    return (
      <>
        {accessError && <p className="mt-3 text-sm text-red-700" role="alert">{accessError}</p>}
        <p className="mt-3 text-sm text-[#77747b]">No members in this group yet.</p>
      </>
    )
  }
  return (
    <>
      {accessError && <p className="mt-3 text-sm text-red-700" role="alert">{accessError}</p>}
      <ul className="mt-3 divide-y divide-[#efedf0]">
        {displayMembers.map((member) => (
          <GroupMemberItem
            canRemove={canRemove}
            isPending={pendingUserId === member.userId}
            key={member.userId}
            member={member}
            onRemove={onRemove}
          />
        ))}
      </ul>
    </>
  )
}

export default GroupMemberList
