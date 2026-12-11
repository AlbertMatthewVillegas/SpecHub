import type { FormEvent } from 'react'

type GroupCreationFormProps = {
  groupName: string
  description: string
  isSaving: boolean
  onGroupNameChange: (value: string) => void
  onDescriptionChange: (value: string) => void
  onSubmit: (event: FormEvent<HTMLFormElement>) => void
}

function GroupCreationForm({
  groupName,
  description,
  isSaving,
  onGroupNameChange,
  onDescriptionChange,
  onSubmit,
}: GroupCreationFormProps) {
  return (
    <form className="mt-6 grid gap-3 sm:grid-cols-[1fr_1fr_auto]" onSubmit={onSubmit}>
      <label className="sr-only" htmlFor="new-group-name">Group name</label>
      <input
        className="h-11 rounded-lg border border-[#e8e6e8] px-3 text-sm outline-none focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20"
        id="new-group-name"
        maxLength={100}
        onChange={(event) => onGroupNameChange(event.target.value)}
        placeholder="Group name"
        required
        value={groupName}
      />
      <label className="sr-only" htmlFor="new-group-description">Description</label>
      <input
        className="h-11 rounded-lg border border-[#e8e6e8] px-3 text-sm outline-none focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20"
        id="new-group-description"
        maxLength={255}
        onChange={(event) => onDescriptionChange(event.target.value)}
        placeholder="Description (optional)"
        value={description}
      />
      <button
        className="rounded-lg bg-[#26443c] px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:cursor-not-allowed disabled:opacity-60"
        disabled={isSaving}
        type="submit"
      >
        Create group
      </button>
    </form>
  )
}

export default GroupCreationForm
