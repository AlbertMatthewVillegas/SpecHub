import type { DocumentAccessUser } from '../../../entities/access'
import type { GroupManagementState } from '../useGroupManagement'
import EmptyGroupState from './EmptyGroupState'
import GroupList from './GroupList'
import GroupLoadingState from './GroupLoadingState'

function GroupListContent({
  documentId,
  state,
  canManage,
  documentUsers,
  onDocumentUserUpdated,
}: {
  documentId: string
  state: GroupManagementState
  canManage: boolean
  documentUsers: DocumentAccessUser[]
  onDocumentUserUpdated: (user: DocumentAccessUser) => void
}) {
  if (state.isLoading) {
    return <GroupLoadingState />
  }
  if (state.groups.length === 0) {
    return <EmptyGroupState />
  }
  return (
    <GroupList
      canManage={canManage}
      documentId={documentId}
      documentUsers={documentUsers}
      groups={state.groups}
      onDocumentUserUpdated={onDocumentUserUpdated}
      state={state}
    />
  )
}

export default GroupListContent
