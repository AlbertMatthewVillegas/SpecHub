import { useCallback, useEffect, useState } from 'react'
import accessService from '../../services/accessService'
import changeRequestService, { type ChangeRequestSummary } from '../../services/changeRequestService'
import mergeGateService, { type BranchProtectionRules, type BranchProtectionSettings } from '../../services/mergeGateService'

type Loaded = { settings: BranchProtectionSettings, open: ChangeRequestSummary[], merged: ChangeRequestSummary[] }

function messageOf(error: unknown, fallback: string) {
  return error instanceof Error ? error.message : fallback
}

/** FR-6.1: A document's branch protection, and the change requests whose gates matter now. */
function useMergeGateSettings(documentId: string) {
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [loadError, setLoadError] = useState('')
  const [busyBranchId, setBusyBranchId] = useState<string | null>(null)
  const [saveError, setSaveError] = useState<{ branchId: string, message: string } | null>(null)
  /** Counts protection changes, so the gates shown below are worked out again. */
  const [revision, setRevision] = useState(0)

  useEffect(() => {
    let cancelled = false
    Promise.all([
      mergeGateService.getBranchProtections(documentId),
      changeRequestService.listAllChangeRequests(documentId, 'OPEN'),
      changeRequestService.listAllChangeRequests(documentId, 'MERGED'),
    ])
      .then(([settings, open, merged]) => !cancelled && setLoaded({ settings, open, merged }))
      .catch((error: unknown) => !cancelled && setLoadError(messageOf(error, 'Unable to load the merge gates.')))
    return () => {
      cancelled = true
    }
  }, [documentId])

  const save = useCallback(async (branchId: string, work: () => Promise<BranchProtectionSettings>) => {
    setBusyBranchId(branchId)
    setSaveError(null)
    try {
      const settings = await work()
      setLoaded((current) => current && { ...current, settings })
      setRevision((count) => count + 1)
      return true
    } catch (error: unknown) {
      setSaveError({ branchId, message: messageOf(error, 'Unable to save the branch protection.') })
      return false
    } finally {
      setBusyBranchId(null)
    }
  }, [])

  const defaultBranchId = loaded?.settings.branches.find((branch) => branch.isDefault)?.branchId
  return {
    settings: loaded?.settings ?? null,
    openRequests: loaded?.open ?? [],
    /** The newest merge into the default branch: the candidate for the approved version (FR-6.6). */
    latestMerged: loaded?.merged
      .filter((request) => request.targetBranchId === defaultBranchId)
      .sort((left, right) => (right.closedAt ?? '').localeCompare(left.closedAt ?? ''))[0] ?? null,
    loadError,
    busyBranchId,
    saveError,
    revision,
    clearSaveError: () => setSaveError(null),
    protect: (branchId: string, rules: BranchProtectionRules) => (
      save(branchId, () => mergeGateService.protectBranch(branchId, rules))),
    setGroups: (branchId: string, approverGroupIds: string[], mergerGroupIds: string[]) => save(branchId, async () => {
      await accessService.setBranchApproverGroups(branchId, approverGroupIds, mergerGroupIds)
      return mergeGateService.getBranchProtections(documentId)
    }),
    unprotect: (branchId: string) => save(branchId, () => mergeGateService.unprotectBranch(branchId)),
  }
}

export default useMergeGateSettings
