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
  onAccessChanged,
}: {
  documentId: string
  state: GroupManagementState
  canManage: boolean
  documentUsers: DocumentAccessUser[]
  onAccessChanged: () => void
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
      onAccessChanged={onAccessChanged}
      state={state}
    />
  )
}

export default GroupListContent
