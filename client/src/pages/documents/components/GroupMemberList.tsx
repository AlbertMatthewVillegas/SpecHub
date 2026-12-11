import type { GroupMember } from '../../../entities/access'
import GroupMemberItem from './GroupMemberItem'

type GroupMemberListProps = {
  members: GroupMember[]
  loadError: string
  isLoading: boolean
  pendingUserId: string | null
  onRemove: (member: GroupMember) => void
}

function GroupMemberList({ members, loadError, isLoading, pendingUserId, onRemove }: GroupMemberListProps) {
  if (loadError) {
    return <p className="mt-3 text-sm text-red-700" role="alert">{loadError}</p>
  }
  if (isLoading) {
    return <p className="mt-3 text-sm text-[#77747b]">Loading group members...</p>
  }
  if (members.length === 0) {
    return <p className="mt-3 text-sm text-[#77747b]">No members in this group yet.</p>
  }
  return (
    <ul className="mt-3 divide-y divide-[#efedf0]">
      {members.map((member) => (
        <GroupMemberItem
          isPending={pendingUserId === member.userId}
          key={member.userId}
          member={member}
          onRemove={onRemove}
        />
      ))}
    </ul>
  )
}

export default GroupMemberList
