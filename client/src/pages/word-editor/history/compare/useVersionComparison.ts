import { useEffect, useState } from 'react'
import versionControlService, { type VersionComparison } from '../../../../services/versionControlService'

export type ComparisonState = {
  isLoading: boolean
  error: string
  comparison: VersionComparison | null
}

type Result = { key: string, error: string, comparison: VersionComparison | null }

/** FR-3.3: Loads the comparison of two versions, reloading whenever either side changes. */
function useVersionComparison(documentId: string, fromCommitId: string, toCommitId: string): ComparisonState {
  const key = `${documentId}:${fromCommitId}:${toCommitId}`
  const [result, setResult] = useState<Result | null>(null)

  useEffect(() => {
    let cancelled = false
    versionControlService.compareVersions(documentId, fromCommitId, toCommitId)
      .then((comparison) => {
        if (!cancelled) {
          setResult({ key, error: '', comparison })
        }
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setResult({ key, error: error instanceof Error ? error.message : 'Unable to compare these versions.', comparison: null })
        }
      })
    return () => {
      cancelled = true
    }
  }, [documentId, fromCommitId, key, toCommitId])

  // The stored result belongs to an earlier pair of versions until the new comparison arrives.
  const isCurrent = result?.key === key
  return {
    isLoading: !isCurrent,
    error: isCurrent ? result.error : '',
    comparison: isCurrent ? result.comparison : null,
  }
}

export default useVersionComparison
