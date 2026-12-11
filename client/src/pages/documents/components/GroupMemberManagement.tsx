import useGroupMemberManagement from '../useGroupMemberManagement'
import GroupErrorMessage from './GroupErrorMessage'
import GroupMemberList from './GroupMemberList'
import GroupMemberSearchForm from './GroupMemberSearchForm'
import GroupSearchResults from './GroupSearchResults'

type GroupMemberManagementProps = {
  documentId: string
  groupId: string
  canManage: boolean
}

function GroupMemberManagement({ documentId, groupId, canManage }: GroupMemberManagementProps) {
  const state = useGroupMemberManagement(documentId, groupId)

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
        isLoading={state.isLoadingMembers}
        loadError={state.membersError}
        accessError={state.documentUsersError}
        members={state.members}
        documentUsers={state.documentUsers}
        onRemove={state.removeMember}
        pendingUserId={state.pendingUserId}
      />
    </section>
  )
}

export default GroupMemberManagement
