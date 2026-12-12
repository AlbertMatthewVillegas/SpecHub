import type { FormEvent } from 'react'
import type { Group } from '../../../entities/access'

type GroupRenameFormProps = {
  group: Group
  editingName: string
  isSaving: boolean
  onNameChange: (value: string) => void
  onSubmit: (event: FormEvent<HTMLFormElement>) => void
  onCancel: () => void
}

function GroupRenameForm({
  group,
  editingName,
  isSaving,
  onNameChange,
  onSubmit,
  onCancel,
}: GroupRenameFormProps) {
  return (
    <form className="flex min-w-0 flex-1 flex-wrap gap-2" onSubmit={onSubmit}>
      <label className="sr-only" htmlFor={`rename-group-${group.id}`}>New group name</label>
      <input
        autoFocus
        className="h-10 min-w-40 flex-1 rounded-lg border border-[#e8e6e8] px-3 text-sm outline-none focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20"
        id={`rename-group-${group.id}`}
        maxLength={100}
        onChange={(event) => onNameChange(event.target.value)}
        required
        value={editingName}
      />
      <button className="rounded-lg bg-[#26443c] px-3 py-2 text-sm font-semibold text-white disabled:opacity-60" disabled={isSaving} type="submit">
        Save
      </button>
      <button className="rounded-lg border border-[#e8e6e8] px-3 py-2 text-sm font-semibold text-[#48454b]" onClick={onCancel} type="button">
        Cancel
      </button>
    </form>
  )
}

export default GroupRenameForm
