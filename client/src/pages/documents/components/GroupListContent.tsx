import type { GroupManagementState } from '../useGroupManagement'
import EmptyGroupState from './EmptyGroupState'
import GroupList from './GroupList'
import GroupLoadingState from './GroupLoadingState'

function GroupListContent({ documentId, state }: { documentId: string; state: GroupManagementState }) {
  if (state.isLoading) {
    return <GroupLoadingState />
  }
  if (state.groups.length === 0) {
    return <EmptyGroupState />
  }
  return <GroupList documentId={documentId} groups={state.groups} state={state} />
}

export default GroupListContent
