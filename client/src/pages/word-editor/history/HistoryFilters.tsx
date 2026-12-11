import { useEffect, useRef, useState } from 'react'
import { Filter, Search, X } from 'lucide-react'
import {
  countActiveFilters,
  emptyHistoryFilter,
  TAGGED_ONLY,
  type CommitHistoryController,
  type HistoryFilterForm,
} from './useCommitHistory'

const SEARCH_DELAY_MS = 300
const MAX_QUERY_LENGTH = 200

/** FR-3.6: Filters the history by author, date range, the branch versions were made on, tag, or description text. */
function HistoryFilters({ history }: { history: CommitHistoryController }) {
  const { filter, setFilter } = history
  const data = history.state.history
  const [isOpen, setIsOpen] = useState(false)
  const [query, setQuery] = useState(filter.query)
  const timerRef = useRef<number | undefined>(undefined)
  const activeCount = countActiveFilters({ ...filter, query: '' })

  useEffect(() => () => window.clearTimeout(timerRef.current), [])

  function change(patch: Partial<HistoryFilterForm>) {
    setFilter((current) => ({ ...current, ...patch }))
  }

  function changeQuery(value: string) {
    setQuery(value)
    window.clearTimeout(timerRef.current)
    timerRef.current = window.setTimeout(() => change({ query: value }), SEARCH_DELAY_MS)
  }

  function clearAll() {
    window.clearTimeout(timerRef.current)
    setQuery('')
    setFilter(emptyHistoryFilter)
  }

  const isFiltered = countActiveFilters(filter) > 0
  const field = 'w-full rounded-md border border-black/15 bg-white px-2 py-1 text-xs outline-none focus:border-[#547462]'
  const label = 'mb-0.5 block text-[11px] font-semibold text-[#5d5a60]'

  return (
    <div className="shrink-0 border-b border-black/10 px-3 py-2">
      <div className="flex items-center gap-1.5">
        <div className="relative min-w-0 flex-1">
          <Search aria-hidden="true" className="pointer-events-none absolute left-2 top-1/2 -translate-y-1/2 text-[#9a979d]" size={13} />
          <input
            aria-label="Search change descriptions"
            className={`${field} py-1.5 pl-7`}
            maxLength={MAX_QUERY_LENGTH}
            onChange={(event) => changeQuery(event.target.value)}
            placeholder="Search descriptions"
            type="search"
            value={query}
          />
        </div>
        <button
          aria-expanded={isOpen}
          className={`inline-flex shrink-0 items-center gap-1 rounded-md border px-2 py-1.5 text-xs font-semibold ${activeCount > 0
            ? 'border-[#547462] bg-[#eef3ea] text-[#26443c]'
            : 'border-black/15 text-[#3d3b40] hover:bg-black/5'}`}
          onClick={() => setIsOpen((open) => !open)}
          type="button"
        >
          <Filter aria-hidden="true" size={12} />
          Filters
          {activeCount > 0 && <span className="rounded-full bg-[#26443c] px-1.5 text-[10px] text-white">{activeCount}</span>}
        </button>
      </div>

      {isOpen && (
        <div className="mt-2 grid grid-cols-2 gap-2">
          <div className="col-span-2">
            <label className={label} htmlFor="history-author">Author</label>
            <select className={field} id="history-author" onChange={(event) => change({ authorId: event.target.value })} value={filter.authorId}>
              <option value="">Anyone</option>
              {data?.facets.authors.map((author) => (
                <option key={author.id} value={author.id}>{author.name ?? 'Unknown author'} ({author.count})</option>
              ))}
            </select>
          </div>
          <div>
            <label className={label} htmlFor="history-branch">Made on branch</label>
            <select
              className={field}
              id="history-branch"
              onChange={(event) => change({ madeOnBranchId: event.target.value })}
              value={filter.madeOnBranchId}
            >
              <option value="">Any branch</option>
              {data?.facets.branches.map((branch) => (
                <option key={branch.id} value={branch.id}>{branch.name ?? 'Deleted branch'} ({branch.count})</option>
              ))}
            </select>
          </div>
          <div>
            <label className={label} htmlFor="history-tag">Tag</label>
            <select className={field} id="history-tag" onChange={(event) => change({ tag: event.target.value })} value={filter.tag}>
              <option value="">Any version</option>
              <option value={TAGGED_ONLY}>Tagged versions</option>
              {data?.facets.tags.map((tag) => <option key={tag.id} value={tag.name ?? ''}>{tag.name}</option>)}
            </select>
          </div>
          <div>
            <label className={label} htmlFor="history-from">From</label>
            <input
              className={field}
              id="history-from"
              max={filter.toDate || undefined}
              onChange={(event) => change({ fromDate: event.target.value })}
              type="date"
              value={filter.fromDate}
            />
          </div>
          <div>
            <label className={label} htmlFor="history-to">To</label>
            <input
              className={field}
              id="history-to"
              min={filter.fromDate || undefined}
              onChange={(event) => change({ toDate: event.target.value })}
              type="date"
              value={filter.toDate}
            />
          </div>
        </div>
      )}

      {isFiltered && data && (
        <div className="mt-2 flex items-center justify-between text-xs text-[#77747b]" role="status">
          <span>Showing {data.matchingCount} of {data.totalCount} versions</span>
          <button className="inline-flex items-center gap-1 font-semibold text-[#547462] hover:text-[#26443c]" onClick={clearAll} type="button">
            <X aria-hidden="true" size={12} />
            Clear filters
          </button>
        </div>
      )}
    </div>
  )
}

export default HistoryFilters
