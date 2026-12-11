import type { GroupManagementState } from '../useGroupManagement'
import EmptyGroupState from './EmptyGroupState'
import GroupList from './GroupList'
import GroupLoadingState from './GroupLoadingState'

function GroupListContent({
  documentId,
  state,
  canManage,
}: {
  documentId: string
  state: GroupManagementState
  canManage: boolean
}) {
  if (state.isLoading) {
    return <GroupLoadingState />
  }
  if (state.groups.length === 0) {
    return <EmptyGroupState />
  }
  return <GroupList canManage={canManage} documentId={documentId} groups={state.groups} state={state} />
}

export default GroupListContent
