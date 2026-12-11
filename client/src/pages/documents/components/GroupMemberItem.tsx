import type { GroupMember } from '../../../entities/access'
import type { Permission, Role } from '../../../entities/common'

type GroupMemberDisplay = Pick<GroupMember, 'userId' | 'email' | 'displayName'> & {
  roles: Role[]
  permissions: Permission[]
  isOwner: boolean
  groupMember: GroupMember | null
}

type GroupMemberItemProps = {
  member: GroupMemberDisplay
  isPending: boolean
  canRemove: boolean
  onRemove: (member: GroupMember) => void
}

function GroupMemberItem({ member, isPending, canRemove, onRemove }: GroupMemberItemProps) {
  const removableGroupMember = member.groupMember
  const roleLabels = member.roles.map((role) => role.split('_')
    .map((part) => `${part.charAt(0)}${part.slice(1).toLowerCase()}`)
    .join(' '))
  const permissionLabels = member.permissions.map((permission) => permission.split('_')
    .map((part) => `${part.charAt(0)}${part.slice(1).toLowerCase()}`)
    .join(' '))

  return (
    <li className="flex items-center justify-between gap-3 py-3">
      <div className="min-w-0">
        <p className="truncate text-sm font-semibold">
          {member.displayName}
          {member.isOwner && <span className="ml-2 rounded-full bg-[#f1edf8] px-2 py-1 text-xs text-[#5b4388]">Owner</span>}
        </p>
        <p className="truncate text-sm text-[#77747b]">{member.email}</p>
        <p className="mt-1 text-xs text-[#77747b]">
          Role: {roleLabels.length > 0 ? roleLabels.join(', ') : 'None assigned'}
        </p>
        <p className="text-xs text-[#77747b]">
          Permissions: {permissionLabels.length > 0 ? permissionLabels.join(', ') : 'None'}
        </p>
      </div>
      {canRemove && removableGroupMember && !member.isOwner && (
        <button
          className="shrink-0 rounded-lg border border-red-200 px-3 py-2 text-sm font-semibold text-red-700 transition hover:bg-red-50 disabled:opacity-60"
          disabled={isPending}
          onClick={() => onRemove(removableGroupMember)}
          type="button"
        >
          {isPending ? 'Removing...' : 'Remove'}
        </button>
      )}
    </li>
  )
}

export default GroupMemberItem
