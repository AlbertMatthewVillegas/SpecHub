import type { FormEvent } from 'react'
import type { GroupMember } from '../../../entities/access'
import type { Permission, Role } from '../../../entities/common'

const roleChoices: Role[] = [
  'AUTHOR',
  'EDITOR',
  'REVIEWER',
  'COMPLIANCE_OFFICER',
  'QUALITY_MANAGER',
  'ADMINISTRATOR',
  'AUDITOR',
]

type GroupMemberDisplay = Pick<GroupMember, 'userId' | 'email' | 'displayName'> & {
  roles: Role[]
  assignedRoles: Role[]
  permissions: Permission[]
  isOwner: boolean
  groupMember: GroupMember | null
}

type GroupMemberItemProps = {
  member: GroupMemberDisplay
  isPending: boolean
  canRemove: boolean
  canManageRoles: boolean
  isChangingRole: boolean
  roleDraft: Role | ''
  isSavingRole: boolean
  roleError: string
  onRoleDraftChange: (role: Role | '') => void
  onStartRoleChange: () => void
  onCancelRoleChange: () => void
  onSaveRoleChange: (role: Role | null) => void
  onRemove: (member: GroupMember) => void
}

function GroupMemberItem({
  member,
  isPending,
  canRemove,
  canManageRoles,
  isChangingRole,
  roleDraft,
  isSavingRole,
  roleError,
  onRoleDraftChange,
  onStartRoleChange,
  onCancelRoleChange,
  onSaveRoleChange,
  onRemove,
}: GroupMemberItemProps) {
  const removableGroupMember = member.groupMember
  const roleLabels = member.roles.map((role) => role.split('_')
    .map((part) => `${part.charAt(0)}${part.slice(1).toLowerCase()}`)
    .join(' '))
  const permissionLabels = member.permissions.map((permission) => permission.split('_')
    .map((part) => `${part.charAt(0)}${part.slice(1).toLowerCase()}`)
    .join(' '))

  function submitRoleChange(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    onSaveRoleChange(roleDraft || null)
  }

  return (
    <li className="flex items-start justify-between gap-3 py-3">
      <div className="min-w-0 flex-1">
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
        {canManageRoles && !member.isOwner && !isChangingRole && (
          <button
            className="mt-2 text-xs font-semibold text-[#34594c] hover:underline"
            onClick={onStartRoleChange}
            type="button"
          >
            Change role and permissions
          </button>
        )}
        {canManageRoles && isChangingRole && (
          <form className="mt-3 grid max-w-md gap-2 rounded-xl border border-[#efedf0] p-3" onSubmit={submitRoleChange}>
            <label className="text-xs font-semibold" htmlFor={`document-role-${member.userId}`}>
              Document role
            </label>
            <select
              className="h-10 rounded-lg border border-[#e8e6e8] bg-white px-3 text-sm"
              id={`document-role-${member.userId}`}
              onChange={(event) => onRoleDraftChange(
                roleChoices.find((role) => role === event.target.value) ?? '',
              )}
              value={roleDraft}
            >
              <option value="">No direct role</option>
              {roleChoices.map((role) => (
                <option key={role} value={role}>
                  {role.split('_').map((part) => `${part.charAt(0)}${part.slice(1).toLowerCase()}`).join(' ')}
                </option>
              ))}
            </select>
            <p className="text-xs text-[#77747b]">
              Permissions update automatically from the selected role. Roles inherited through groups remain in effect.
            </p>
            {roleError && <p className="text-sm text-red-700" role="alert">{roleError}</p>}
            <div className="flex gap-2">
              <button
                className="rounded-lg bg-[#26443c] px-3 py-2 text-xs font-semibold text-white disabled:opacity-60"
                disabled={isSavingRole}
                type="submit"
              >
                {isSavingRole ? 'Saving...' : 'Save role'}
              </button>
              <button
                className="rounded-lg border border-[#e8e6e8] px-3 py-2 text-xs font-semibold text-[#48454b]"
                disabled={isSavingRole}
                onClick={onCancelRoleChange}
                type="button"
              >
                Cancel
              </button>
            </div>
          </form>
        )}
      </div>
      <div className="flex shrink-0 flex-col gap-2 sm:flex-row">
        {canRemove && removableGroupMember && !member.isOwner && (
          <button
            className="rounded-lg border border-red-200 px-3 py-2 text-sm font-semibold text-red-700 transition hover:bg-red-50 disabled:opacity-60"
            disabled={isPending}
            onClick={() => onRemove(removableGroupMember)}
            type="button"
          >
            {isPending ? 'Removing...' : 'Remove'}
          </button>
        )}
      </div>
    </li>
  )
}

export default GroupMemberItem
