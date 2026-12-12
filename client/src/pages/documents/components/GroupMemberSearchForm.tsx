import type { FormEvent } from 'react'

type GroupMemberSearchFormProps = {
  groupId: string
  query: string
  isSearching: boolean
  onQueryChange: (value: string) => void
  onSubmit: (event: FormEvent<HTMLFormElement>) => void
}

function GroupMemberSearchForm({ groupId, query, isSearching, onQueryChange, onSubmit }: GroupMemberSearchFormProps) {
  const searchInputId = `group-member-search-${groupId}`

  return (
    <form className="mt-4 flex flex-wrap gap-2" onSubmit={onSubmit}>
      <label className="sr-only" htmlFor={searchInputId}>Search users by name or email</label>
      <input
        className="h-10 min-w-48 flex-1 rounded-lg border border-[#e8e6e8] px-3 text-sm outline-none focus:border-[#8caa91] focus:ring-2 focus:ring-[#8caa91]/20"
        id={searchInputId}
        maxLength={100}
        minLength={2}
        onChange={(event) => onQueryChange(event.target.value)}
        placeholder="Search users by name or email"
        type="search"
        value={query}
      />
      <button
        className="rounded-lg border border-[#e8e6e8] px-4 py-2 text-sm font-semibold text-[#48454b] transition hover:bg-[#f7f6f2] disabled:opacity-60"
        disabled={isSearching}
        type="submit"
      >
        {isSearching ? 'Searching...' : 'Search'}
      </button>
    </form>
  )
}

export default GroupMemberSearchForm
