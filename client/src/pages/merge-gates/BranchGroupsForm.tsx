import { useState } from 'react'
import { Link } from 'react-router'
import type { BranchGroups } from '../../services/mergeGateService'

type BranchGroupsFormProps = {
  current: BranchGroups
  groups: { id: string, name: string }[]
  isSaving: boolean
  onSave: (approverGroupIds: string[], mergerGroupIds: string[]) => void
  onCancel: () => void
}

type GroupChecklistProps = {
  legend: string
  groups: BranchGroupsFormProps['groups']
  selected: string[]
  onChange: (groupIds: string[]) => void
}

function GroupChecklist({ legend, groups, selected, onChange }: GroupChecklistProps) {
  return (
    <fieldset className="min-w-0">
      <legend className="text-sm font-semibold">{legend}</legend>
      <div className="mt-2 space-y-2">
        {groups.map((group) => (
          <label className="flex items-start gap-2 text-sm" key={group.id}>
            <input
              checked={selected.includes(group.id)}
              className="mt-0.5 size-4 shrink-0 accent-[#26443c]"
              onChange={(event) => onChange(event.target.checked
                ? [...selected, group.id]
                : selected.filter((groupId) => groupId !== group.id))}
              type="checkbox"
            />
            <span className="min-w-0 break-words">{group.name}</span>
          </label>
        ))}
      </div>
      <p className="mt-2 text-xs text-[#77747b]">{selected.length === 0 ? 'None selected: any group.' : 'Only the selected groups.'}</p>
    </fieldset>
  )
}

/** FR-8.6: Which groups may approve and merge on a protected branch. Shown to administrators only. */
function BranchGroupsForm({ current, groups, isSaving, onSave, onCancel }: BranchGroupsFormProps) {
  const [approvers, setApprovers] = useState(current.approverGroupIds ?? [])
  const [mergers, setMergers] = useState(current.mergerGroupIds ?? [])

  if (groups.length === 0) {
    return (
      <div className="mt-4 flex flex-wrap items-center justify-between gap-3 rounded-xl bg-[#f7f6f2] p-4 text-sm">
        <p>
          This document has no groups yet.{' '}
          <Link className="font-semibold text-[#547462] hover:underline" to="?section=access">Create one in Access groups</Link>
        </p>
        <button className="rounded-lg px-4 py-2 font-semibold text-[#5d5a60] hover:bg-black/5" onClick={onCancel} type="button">Cancel</button>
      </div>
    )
  }
  return (
    <form
      className="mt-4 space-y-4 rounded-xl bg-[#f7f6f2] p-4"
      onSubmit={(event) => {
        event.preventDefault()
        onSave(approvers, mergers)
      }}
    >
      <p className="text-xs leading-5 text-[#77747b]">
        Members also need a role that allows approving or merging. This applies to everyone, administrators included.
      </p>
      <div className="grid gap-5 sm:grid-cols-2">
        <GroupChecklist groups={groups} legend="Groups that can approve" onChange={setApprovers} selected={approvers} />
        <GroupChecklist groups={groups} legend="Groups that can merge" onChange={setMergers} selected={mergers} />
      </div>
      <div className="flex gap-2">
        <button
          className="rounded-lg bg-[#26443c] px-4 py-2 text-sm font-semibold text-white hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60"
          disabled={isSaving}
          type="submit"
        >
          {isSaving ? 'Saving...' : 'Save groups'}
        </button>
        <button className="rounded-lg px-4 py-2 text-sm font-semibold text-[#5d5a60] hover:bg-black/5" onClick={onCancel} type="button">
          Cancel
        </button>
      </div>
    </form>
  )
}

export default BranchGroupsForm
