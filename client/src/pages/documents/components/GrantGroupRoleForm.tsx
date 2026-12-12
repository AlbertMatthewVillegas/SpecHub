import { useState, type FormEvent } from 'react'
import type { Group } from '../../../entities/access'
import type { Role } from '../../../entities/common'
import roleLabel from '../../merge-gates/roleLabel'
import { roleChoices } from '../accessOptions'

type GrantGroupRoleFormProps = {
  group: Group
  canManage: boolean
  isSaving: boolean
  onSave: (groupId: string, role: Role | null) => void
}

/** FR-8.4: the role a group gives all its members on the document. */
function GrantGroupRoleForm({ group, canManage, isSaving, onSave }: GrantGroupRoleFormProps) {
  const [draft, setDraft] = useState<Role | ''>(group.role ?? '')

  if (!canManage) {
    return (
      <p className="mt-2 text-xs text-[#77747b]">
        Group role: {group.role ? roleLabel(group.role) : 'None assigned'}
      </p>
    )
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    onSave(group.id, draft || null)
  }

  return (
    <form className="mt-3" onSubmit={submit}>
      <label className="text-xs font-semibold" htmlFor={`group-role-${group.id}`}>Group role</label>
      <div className="mt-1 flex flex-wrap gap-2">
        <select
          aria-describedby={`group-role-hint-${group.id}`}
          className="h-10 rounded-lg border border-[#e8e6e8] bg-white px-3 text-sm"
          disabled={isSaving}
          id={`group-role-${group.id}`}
          onChange={(event) => setDraft(roleChoices.find((role) => role === event.target.value) ?? '')}
          value={draft}
        >
          <option value="">No role</option>
          {roleChoices.map((role) => <option key={role} value={role}>{roleLabel(role)}</option>)}
        </select>
        <button
          className="rounded-lg bg-[#26443c] px-3 py-2 text-xs font-semibold text-white disabled:opacity-60"
          disabled={isSaving || draft === (group.role ?? '')}
          type="submit"
        >
          Save group role
        </button>
      </div>
      <p className="mt-1 text-xs text-[#77747b]" id={`group-role-hint-${group.id}`}>
        Every member gets this role, along with any roles they have directly or through other groups.
        {' '}Members with no role cannot open the document.
      </p>
    </form>
  )
}

export default GrantGroupRoleForm
