import type { DocumentAccessUser, Group } from '../../../entities/access'
import type { GroupManagementState } from '../useGroupManagement'
import GroupRowActions from './GroupRowActions'
import GroupRowContent from './GroupRowContent'
import GroupMemberManagement from './GroupMemberManagement'

type GroupListItemProps = {
  documentId: string
  group: Group
  state: GroupManagementState
  canManage: boolean
  documentUsers: DocumentAccessUser[]
  onDocumentUserUpdated: (user: DocumentAccessUser) => void
}

function GroupListItem({ documentId, group, state, canManage, documentUsers, onDocumentUserUpdated }: GroupListItemProps) {
  const isEditing = state.editingGroupId === group.id

  return (
    <li className="py-4 first:pt-0 last:pb-0">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <GroupRowContent
          editingName={state.editingName}
          group={group}
          isEditing={isEditing}
          isSaving={state.isSaving}
          onCancel={state.cancelRenaming}
          onNameChange={state.setEditingName}
          onRename={state.renameGroup}
        />
        <GroupRowActions
          canManage={canManage}
          group={group}
          isEditing={isEditing}
          isSaving={state.isSaving}
          onDelete={state.deleteGroup}
          onRename={() => state.startRenaming(group)}
        />
      </div>
      <GroupMemberManagement
        canManage={canManage}
        documentId={documentId}
        documentUsers={documentUsers}
        groupId={group.id}
        onDocumentUserUpdated={onDocumentUserUpdated}
      />
    </li>
  )
}

export default GroupListItem
