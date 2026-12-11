import useGroupMemberManagement from '../useGroupMemberManagement'
import GroupErrorMessage from './GroupErrorMessage'
import GroupMemberList from './GroupMemberList'
import GroupMemberSearchForm from './GroupMemberSearchForm'
import GroupSearchResults from './GroupSearchResults'
import type { DocumentAccessUser } from '../../../entities/access'

type GroupMemberManagementProps = {
  documentId: string
  groupId: string
  canManage: boolean
  documentUsers: DocumentAccessUser[]
  onDocumentUserUpdated: (user: DocumentAccessUser) => void
}

function GroupMemberManagement({
  documentId,
  groupId,
  canManage,
  documentUsers,
  onDocumentUserUpdated,
}: GroupMemberManagementProps) {
  const state = useGroupMemberManagement(documentId, groupId, documentUsers, onDocumentUserUpdated)

  return (
    <section
      aria-label={canManage ? 'Manage group members' : 'Group members'}
      className="mt-5 border-t border-[#efedf0] pt-4"
    >
      {canManage && (
        <>
          <h4 className="text-sm font-semibold">Add members</h4>
          <GroupMemberSearchForm
            groupId={groupId}
            isSearching={state.isSearching}
            onQueryChange={state.setQuery}
            onSubmit={state.searchUsers}
            query={state.query}
          />
          <GroupSearchResults
            hasSearched={state.hasSearched}
            isSearching={state.isSearching}
            onAdd={state.addMember}
            pendingUserId={state.pendingUserId}
            results={state.searchResults}
          />
          <GroupErrorMessage message={state.error} />
        </>
      )}
      <h4 className="text-sm font-semibold">Group members</h4>
      <GroupMemberList
        canRemove={canManage}
        canManageRoles={canManage}
        isLoading={state.isLoadingMembers}
        loadError={state.membersError}
        members={state.members}
        documentUsers={documentUsers}
        isUpdatingRole={state.isUpdatingRole}
        onCancelRoleChange={state.cancelRoleChange}
        onRemove={state.removeMember}
        onRoleDraftChange={state.setRoleDraft}
        onSaveRoleChange={state.saveRoleChange}
        onStartRoleChange={state.startRoleChange}
        pendingUserId={state.pendingUserId}
        roleChangeUserId={state.roleChangeUserId}
        roleDraft={state.roleDraft}
        roleError={state.roleError}
      />
    </section>
  )
}

export default GroupMemberManagement
