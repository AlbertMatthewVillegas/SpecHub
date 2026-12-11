import type { GroupMember } from '../../../entities/access'

type GroupMemberItemProps = {
  member: GroupMember
  isPending: boolean
  onRemove: (member: GroupMember) => void
}

function GroupMemberItem({ member, isPending, onRemove }: GroupMemberItemProps) {
  return (
    <li className="flex items-center justify-between gap-3 py-3">
      <div className="min-w-0">
        <p className="truncate text-sm font-semibold">{member.displayName}</p>
        <p className="truncate text-sm text-[#77747b]">{member.email}</p>
      </div>
      <button
        className="shrink-0 rounded-lg border border-red-200 px-3 py-2 text-sm font-semibold text-red-700 transition hover:bg-red-50 disabled:opacity-60"
        disabled={isPending}
        onClick={() => onRemove(member)}
        type="button"
      >
        {isPending ? 'Removing...' : 'Remove'}
      </button>
    </li>
  )
}

export default GroupMemberItem
