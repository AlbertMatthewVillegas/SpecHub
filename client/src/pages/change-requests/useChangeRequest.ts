import { useCallback, useEffect, useState } from 'react'
import type { ConflictResolutionChoice } from '../../entities/common'
import changeRequestService, {
  type ChangeRequestDetail,
  type CommentInput,
  type MergeStatus,
} from '../../services/changeRequestService'
import type { DocumentBlockInput } from '../../services/documentService'

type Loaded = { key: string, error: string, detail: ChangeRequestDetail | null }

function messageOf(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

/**
 * FR-4.1 to FR-4.6: Loads a change request and runs its actions. Every action that depends on what the user
 * reviewed sends the branch heads the page was loaded with, so nothing is merged or resolved that was not shown.
 */
function useChangeRequest(changeRequestId: string) {
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [reloadCount, setReloadCount] = useState(0)
  const [busyAction, setBusyAction] = useState<string | null>(null)
  const [actionError, setActionError] = useState('')
  const key = `${changeRequestId}:${reloadCount}`

  useEffect(() => {
    let cancelled = false
    changeRequestService.getChangeRequest(changeRequestId)
      .then((detail) => !cancelled && setLoaded({ key, error: '', detail }))
      .catch((error: unknown) => !cancelled && setLoaded({ key, error: messageOf(error, 'Unable to load the change request.'), detail: null }))
    return () => {
      cancelled = true
    }
  }, [changeRequestId, key])

  // While reloading, keep showing the last loaded request.
  const detail = loaded?.detail ?? null
  const isLoading = loaded === null
  const isReloading = loaded !== null && loaded.key !== key
  const loadError = loaded?.key === key ? loaded.error : ''

  const reload = useCallback(() => {
    setActionError('')
    setReloadCount((count) => count + 1)
  }, [])

  const run = useCallback(async <T,>(action: string, fallback: string, work: () => Promise<T>): Promise<T | null> => {
    setBusyAction(action)
    setActionError('')
    try {
      return await work()
    } catch (error: unknown) {
      setActionError(messageOf(error, fallback))
      return null
    } finally {
      setBusyAction(null)
    }
  }, [])

  const setMerge = useCallback((merge: MergeStatus) => {
    setLoaded((current) => current?.detail ? { ...current, detail: { ...current.detail, merge } } : current)
  }, [])

  const setDetail = useCallback((next: ChangeRequestDetail) => {
    setLoaded((current) => ({ key: current?.key ?? key, error: '', detail: next }))
  }, [key])

  function heads() {
    const merge = detail?.merge
    if (!merge?.sourceHeadCommitId || !merge.targetHeadCommitId) {
      throw new Error('Reload the change request and try again.')
    }
    return { sourceHeadCommitId: merge.sourceHeadCommitId, targetHeadCommitId: merge.targetHeadCommitId }
  }

  async function resolveConflict(conflictId: string, choice: ConflictResolutionChoice, blocks?: DocumentBlockInput[]) {
    const merge = await run(`resolve:${conflictId}`, 'Unable to resolve the conflict.',
      () => changeRequestService.resolveConflict(changeRequestId, conflictId, choice, heads(), blocks))
    if (merge) {
      setMerge(merge)
    }
    return merge !== null
  }

  async function detectConflicts() {
    const merge = await run('detect', 'Unable to check for conflicts.', () => changeRequestService.detectConflicts(changeRequestId))
    if (merge) {
      setMerge(merge)
    }
  }

  async function merge(rationale: string) {
    const merged = await run('merge', 'Unable to merge the change request.',
      () => changeRequestService.mergeChangeRequest(changeRequestId, heads(), rationale))
    if (merged) {
      setDetail(merged)
    }
    return merged !== null
  }

  async function close(outcome: 'reject' | 'withdraw', reason: string) {
    const closed = await run(outcome, `Unable to ${outcome} the change request.`, () => outcome === 'reject'
      ? changeRequestService.rejectChangeRequest(changeRequestId, reason)
      : changeRequestService.withdrawChangeRequest(changeRequestId, reason))
    if (closed) {
      setDetail(closed)
    }
    return closed !== null
  }

  async function comment(input: CommentInput) {
    const added = await run('comment', 'Unable to add the comment.',
      () => changeRequestService.commentOnChangeRequest(changeRequestId, input))
    if (added) {
      setLoaded((current) => current?.detail
        ? { ...current, detail: { ...current.detail, comments: [...current.detail.comments, added] } }
        : current)
    }
    return added !== null
  }

  return {
    detail,
    /** Changes whenever the request has been loaded again. */
    loadedKey: loaded?.key ?? '',
    isLoading,
    isReloading,
    loadError,
    busyAction,
    actionError,
    dismissActionError: () => setActionError(''),
    reload,
    detectConflicts,
    resolveConflict,
    merge,
    close,
    comment,
  }
}

export type ChangeRequestState = ReturnType<typeof useChangeRequest>

export default useChangeRequest
