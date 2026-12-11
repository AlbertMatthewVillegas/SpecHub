import type { Group } from '../../../entities/access'
import type { GroupManagementState } from '../useGroupManagement'
import GroupListItem from './GroupListItem'

function GroupList({ documentId, groups, state, canManage }: {
  documentId: string
  groups: Group[]
  state: GroupManagementState
  canManage: boolean
}) {
  return (
    <ul className="mt-6 divide-y divide-[#efedf0]">
      {groups.map((group) => (
        <GroupListItem canManage={canManage} documentId={documentId} group={group} key={group.id} state={state} />
      ))}
    </ul>
  )
}

export default GroupList
