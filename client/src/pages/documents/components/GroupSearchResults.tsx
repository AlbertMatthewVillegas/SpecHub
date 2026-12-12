import type { GroupUser } from '../../../entities/access'
import GroupSearchResultItem from './GroupSearchResultItem'

type GroupSearchResultsProps = {
  results: GroupUser[]
  hasSearched: boolean
  isSearching: boolean
  pendingUserId: string | null
  onAdd: (user: GroupUser) => void
}

function GroupSearchResults({
  results,
  hasSearched,
  isSearching,
  pendingUserId,
  onAdd,
}: GroupSearchResultsProps) {
  if (isSearching) {
    return <p className="mt-3 text-sm text-[#77747b]">Searching users...</p>
  }
  if (!hasSearched) {
    return null
  }
  if (results.length === 0) {
    return <p className="mt-3 text-sm text-[#77747b]">No matching users found.</p>
  }
  return (
    <ul className="mt-3 divide-y divide-[#efedf0]">
      {results.map((user) => (
        <GroupSearchResultItem
          isPending={pendingUserId === user.id}
          key={user.id}
          onAdd={onAdd}
          user={user}
        />
      ))}
    </ul>
  )
}

export default GroupSearchResults
