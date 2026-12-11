import type { DocumentAccessUser, Group } from '../../../entities/access'
import type { GroupManagementState } from '../useGroupManagement'
import GroupListItem from './GroupListItem'

function GroupList({ documentId, groups, state, canManage, documentUsers, onDocumentUserUpdated }: {
  documentId: string
  groups: Group[]
  state: GroupManagementState
  canManage: boolean
  documentUsers: DocumentAccessUser[]
  onDocumentUserUpdated: (user: DocumentAccessUser) => void
}) {
  return (
    <ul className="mt-6 divide-y divide-[#efedf0]">
      {groups.map((group) => (
        <GroupListItem
          canManage={canManage}
          documentId={documentId}
          documentUsers={documentUsers}
          group={group}
          key={group.id}
          onDocumentUserUpdated={onDocumentUserUpdated}
          state={state}
        />
      ))}
    </ul>
  )
}

export default GroupList
