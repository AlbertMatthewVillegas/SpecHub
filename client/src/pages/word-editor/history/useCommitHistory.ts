import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import versionControlService, { type CommitHistory, type HistoryFilter } from '../../../services/versionControlService'

const PAGE_SIZE = 50

export type CommitHistoryState = {
  isLoading: boolean
  error: string
  history: CommitHistory | null
}

/** The history filter as the user sets it; dates are calendar days (yyyy-mm-dd) in the user's time zone. */
export type HistoryFilterForm = {
  authorId: string
  fromDate: string
  toDate: string
  madeOnBranchId: string
  /** '' for any version, TAGGED_ONLY for any tagged version, or a tag name. */
  tag: string
  query: string
}

export const TAGGED_ONLY = '__tagged__'

export const emptyHistoryFilter: HistoryFilterForm = {
  authorId: '',
  fromDate: '',
  toDate: '',
  madeOnBranchId: '',
  tag: '',
  query: '',
}

/** How many filters are set, for the filter button's badge. */
export function countActiveFilters(form: HistoryFilterForm) {
  return Object.values(form).filter((value) => value.trim() !== '').length
}

/** Turns calendar days into the start of the first day and the end of the last, in the user's time zone. */
function toApiFilter(form: HistoryFilterForm): HistoryFilter {
  const dayStart = (value: string) => {
    const [year, month, day] = value.split('-').map(Number)
    return new Date(year, month - 1, day, 0, 0, 0, 0)
  }
  const since = form.fromDate ? dayStart(form.fromDate).toISOString() : null
  let until: string | null = null
  if (form.toDate) {
    const end = dayStart(form.toDate)
    end.setDate(end.getDate() + 1)
    until = new Date(end.getTime() - 1).toISOString()
  }
  return {
    authorId: form.authorId || null,
    since,
    until,
    madeOnBranchId: form.madeOnBranchId || null,
    tag: form.tag && form.tag !== TAGGED_ONLY ? form.tag : null,
    taggedOnly: form.tag === TAGGED_ONLY,
    query: form.query.trim() || null,
  }
}

/**
 * FR-2.4, FR-3.5, FR-3.6: A branch's commit history for the editor, newest first, optionally filtered. Lives above
 * the editor so it survives switching between the branch's versions; {@code branchId} null means the default branch.
 */
function useCommitHistory(documentId: string, branchId: string | null) {
  const [state, setState] = useState<CommitHistoryState>({ isLoading: true, error: '', history: null })
  const [filter, setFilter] = useState<HistoryFilterForm>(emptyHistoryFilter)
  const apiFilter = useMemo(() => toApiFilter(filter), [filter])
  const limitRef = useRef(PAGE_SIZE)
  const requestRef = useRef(0)

  const load = useCallback(async (limit: number) => {
    const request = requestRef.current + 1
    requestRef.current = request
    limitRef.current = limit
    setState((current) => ({ ...current, isLoading: true, error: '' }))
    try {
      const history = await versionControlService.getCommitHistory(documentId, branchId, limit, apiFilter)
      if (requestRef.current === request) {
        setState({ isLoading: false, error: '', history })
      }
    } catch (error: unknown) {
      if (requestRef.current === request) {
        setState((current) => ({
          ...current,
          isLoading: false,
          error: error instanceof Error ? error.message : 'Unable to load the version history.',
        }))
      }
    }
  }, [apiFilter, branchId, documentId])

  useEffect(() => {
    void load(PAGE_SIZE)
  }, [load])

  const refresh = useCallback(() => load(limitRef.current), [load])
  const loadMore = useCallback(() => load(limitRef.current + PAGE_SIZE), [load])

  const checkedHeadRef = useRef<string | null>(null)
  /** Reloads once for each new branch head the loaded history does not show, such as after a save. */
  const refreshIfBehind = useCallback((headCommitId: string | null) => {
    if (!headCommitId || checkedHeadRef.current === headCommitId) {
      return
    }
    checkedHeadRef.current = headCommitId
    const head = state.history?.commits.find((commit) => commit.isHead)
    if (state.history && head?.id !== headCommitId) {
      void refresh()
    }
  }, [refresh, state.history])

  return { state, filter, setFilter, refresh, loadMore, refreshIfBehind }
}

export type CommitHistoryController = ReturnType<typeof useCommitHistory>

export default useCommitHistory
