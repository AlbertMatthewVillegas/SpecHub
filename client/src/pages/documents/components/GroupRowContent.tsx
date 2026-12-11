import type { FormEvent } from 'react'
import type { Group } from '../../../entities/access'
import GroupRenameForm from './GroupRenameForm'
import GroupSummary from './GroupSummary'

type GroupRowContentProps = {
  group: Group
  isEditing: boolean
  editingName: string
  isSaving: boolean
  onNameChange: (value: string) => void
  onRename: (event: FormEvent<HTMLFormElement>, groupId: string) => void
  onCancel: () => void
}

function GroupRowContent({
  group,
  isEditing,
  editingName,
  isSaving,
  onNameChange,
  onRename,
  onCancel,
}: GroupRowContentProps) {
  if (isEditing) {
    return (
      <GroupRenameForm
        editingName={editingName}
        group={group}
        isSaving={isSaving}
        onCancel={onCancel}
        onNameChange={onNameChange}
        onSubmit={(event) => onRename(event, group.id)}
      />
    )
  }

  return <GroupSummary group={group} />
}

export default GroupRowContent
