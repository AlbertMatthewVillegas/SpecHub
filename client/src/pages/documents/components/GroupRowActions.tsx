import type { Group } from '../../../entities/access'

type GroupRowActionsProps = {
  group: Group
  canManage: boolean
  isEditing: boolean
  isSaving: boolean
  onRename: () => void
  onDelete: (group: Group) => void
}

function GroupRowActions({ group, canManage, isEditing, isSaving, onRename, onDelete }: GroupRowActionsProps) {
  if (!canManage || isEditing) {
    return null
  }

  return (
    <div className="flex gap-2">
      <button
        className="rounded-lg border border-[#e8e6e8] px-3 py-2 text-sm font-semibold text-[#48454b] transition hover:bg-[#f7f6f2] disabled:opacity-60"
        disabled={isSaving}
        onClick={onRename}
        type="button"
      >
        Rename
      </button>
      <button
        className="rounded-lg border border-red-200 px-3 py-2 text-sm font-semibold text-red-700 transition hover:bg-red-50 disabled:opacity-60"
        disabled={isSaving}
        onClick={() => onDelete(group)}
        type="button"
      >
        Delete
      </button>
    </div>
  )
}

export default GroupRowActions
