import type { GroupUser } from '../../../entities/access'

type GroupSearchResultItemProps = {
  user: GroupUser
  isPending: boolean
  onAdd: (user: GroupUser) => void
}

function GroupSearchResultItem({ user, isPending, onAdd }: GroupSearchResultItemProps) {
  return (
    <li className="flex items-center justify-between gap-3 py-3">
      <div className="min-w-0">
        <p className="truncate text-sm font-semibold">{user.displayName}</p>
        <p className="truncate text-sm text-[#77747b]">{user.email}</p>
      </div>
      <button
        className="shrink-0 rounded-lg bg-[#26443c] px-3 py-2 text-sm font-semibold text-white transition hover:bg-[#1d3831] disabled:opacity-60"
        disabled={isPending}
        onClick={() => onAdd(user)}
        type="button"
      >
        {isPending ? 'Adding...' : 'Add to group'}
      </button>
    </li>
  )
}

export default GroupSearchResultItem
