import { useEffect, useState } from 'react'
import complianceService from '../../services/complianceService'
import mergeGateService, { type MergeGateStatus } from '../../services/mergeGateService'

function messageOf(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

/**
 * Loads a change request's merge gates and runs the review actions.
 *
 * @param refreshKey loads the gates again when it changes
 * @param onChanged called after an action, for whatever else depends on the gates
 */
function useMergeGateStatus(changeRequestId: string, refreshKey: string, onChanged?: () => void) {
  const [status, setStatus] = useState<MergeGateStatus | null>(null)
  const [loadError, setLoadError] = useState('')
  const [busyAction, setBusyAction] = useState<string | null>(null)
  const [actionError, setActionError] = useState('')

  useEffect(() => {
    let cancelled = false
    mergeGateService.getMergeGateStatus(changeRequestId)
      .then((loaded) => {
        if (!cancelled) {
          setStatus(loaded)
          setLoadError('')
        }
      })
      .catch((error: unknown) => !cancelled && setLoadError(messageOf(error, 'Unable to load the merge gates.')))
    return () => {
      cancelled = true
    }
  }, [changeRequestId, refreshKey])

  async function run(action: string, work: (current: MergeGateStatus) => Promise<MergeGateStatus>) {
    if (!status) {
      return false
    }
    setBusyAction(action)
    setActionError('')
    try {
      setStatus(await work(status))
      onChanged?.()
      return true
    } catch (error: unknown) {
      setActionError(messageOf(error, `Unable to ${action}.`))
      return false
    } finally {
      setBusyAction(null)
    }
  }

  function reviewedHead(current: MergeGateStatus) {
    if (!current.sourceHeadCommitId) {
      throw new Error('This branch has no saved version to review.')
    }
    return current.sourceHeadCommitId
  }

  return {
    status,
    loadError,
    busyAction,
    actionError,
    clearActionError: () => setActionError(''),
    approve: () => run('approve', (current) => (
      mergeGateService.approveChangeRequest(changeRequestId, reviewedHead(current)))),
    requestChanges: (comment: string) => run('request changes', (current) => (
      mergeGateService.rejectApproval(changeRequestId, reviewedHead(current), comment))),
    clearReviews: () => run('clear the reviews', () => mergeGateService.invalidateApprovals(changeRequestId)),
    rerunChecks: () => run('run the checks', async (current) => {
      if (current.checks.runId) {
        await complianceService.rerunChecks(current.documentId, current.checks.runId)
      }
      return mergeGateService.getMergeGateStatus(changeRequestId)
    }),
    setApprovedVersion: () => run('approve the version', async (current) => {
      await mergeGateService.setApprovedVersion(changeRequestId, current.mergedVersion?.approvedCommitId ?? null)
      return mergeGateService.getMergeGateStatus(changeRequestId)
    }),
  }
}

export default useMergeGateStatus
