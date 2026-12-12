import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import accessService from '../../services/accessService'
import authService from '../../services/authservice'
import complianceService, {
  type ComplianceCheckRunItem,
  type ComplianceRuleItem,
  type ComplianceRuleVersionItem,
} from '../../services/complianceService'

type ResultsTab = 'checks' | 'versions' | 'in-force'

function useComplianceCheckResults() {
  const { documentId } = useParams()
  const [runs, setRuns] = useState<ComplianceCheckRunItem[]>([])
  const [runPage, setRunPage] = useState(0)
  const [totalRunPages, setTotalRunPages] = useState(0)
  const [isLoadingRuns, setIsLoadingRuns] = useState(false)
  const [rules, setRules] = useState<ComplianceRuleItem[]>([])
  const [histories, setHistories] = useState<Record<string, ComplianceRuleVersionItem[]>>({})
  const [inForce, setInForce] = useState<ComplianceRuleVersionItem[]>([])
  const [at, setAt] = useState(() => new Date().toISOString().slice(0, 16))
  const [activeTab, setActiveTab] = useState<ResultsTab>('checks')
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isLoadingHistory, setIsLoadingHistory] = useState(false)
  const [isLoadingInForce, setIsLoadingInForce] = useState(false)
  const [canRerun, setCanRerun] = useState(false)
  const [pendingRunId, setPendingRunId] = useState<string | null>(null)

  useEffect(() => {
    if (!documentId) {
      return
    }

    let isMounted = true
    Promise.all([
      complianceService.getCheckResults(documentId, 0),
      complianceService.getRules(documentId),
    ])
      .then(([checkRuns, documentRules]) => {
        if (isMounted) {
          setRuns(checkRuns.items)
          setTotalRunPages(checkRuns.totalPages)
          setRules(documentRules)
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setError(requestError instanceof Error ? requestError.message : 'Unable to load compliance results.')
        }
      })
      .finally(() => {
        if (isMounted) {
          setIsLoading(false)
        }
      })

    return () => {
      isMounted = false
    }
  }, [documentId])

  useEffect(() => {
    if (!documentId) {
      return
    }

    let isMounted = true
    const userId = authService.getCurrentUser()?.id
    accessService.getDocumentUsers(documentId)
      .then((users) => {
        if (isMounted) {
          setCanRerun(users.some((user) => user.userId === userId && user.permissions.includes('COMMENT')))
        }
      })
      .catch(() => undefined) // Without the user's permissions the page is read-only.

    return () => {
      isMounted = false
    }
  }, [documentId])

  useEffect(() => {
    if (!documentId || activeTab !== 'versions' || rules.length === 0) {
      return
    }

    let isMounted = true
    const targetDocumentId = documentId
    Promise.all(rules.map(async (rule) => [
      rule.id,
      await complianceService.getRuleVersionHistory(targetDocumentId, rule.id),
    ] as const))
      .then((entries) => {
        if (isMounted) {
          setHistories(Object.fromEntries(entries))
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setError(requestError instanceof Error ? requestError.message : 'Unable to load rule version history.')
        }
      })
      .finally(() => {
        if (isMounted) {
          setIsLoadingHistory(false)
        }
      })

    return () => {
      isMounted = false
    }
  }, [activeTab, documentId, rules])

  async function loadRunPage(page: number) {
    if (!documentId) {
      return
    }
    setError('')
    setIsLoadingRuns(true)
    try {
      const result = await complianceService.getCheckResults(documentId, page)
      setRuns(result.items)
      setRunPage(page)
      setTotalRunPages(result.totalPages)
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to load compliance results.')
    } finally {
      setIsLoadingRuns(false)
    }
  }

  async function rerunChecks(runId: string) {
    if (!documentId) {
      return
    }
    setPendingRunId(runId)
    setError('')
    try {
      await complianceService.rerunChecks(documentId, runId)
      await loadRunPage(0)
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to rerun compliance checks.')
    } finally {
      setPendingRunId(null)
    }
  }

  async function loadRulesInForce() {
    if (!documentId) {
      return
    }
    setError('')
    setIsLoadingInForce(true)
    try {
      const timestamp = new Date(at).toISOString()
      setInForce(await complianceService.getRulesInForceAt(documentId, timestamp))
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to load rules in force.')
    } finally {
      setIsLoadingInForce(false)
    }
  }

  function selectTab(tab: ResultsTab) {
    if (tab === 'versions' && rules.length > 0) {
      setIsLoadingHistory(true)
    }
    setActiveTab(tab)
  }

  return {
    activeTab,
    at,
    canRerun,
    error: !documentId ? 'A document is required to view compliance results.' : error,
    histories,
    inForce,
    isLoading: documentId ? isLoading : false,
    isLoadingHistory,
    isLoadingInForce,
    isLoadingRuns,
    loadRunPage,
    pendingRunId,
    rules,
    runPage,
    runs,
    totalRunPages,
    setActiveTab: selectTab,
    setAt,
    loadRulesInForce,
    rerunChecks,
  }
}

export default useComplianceCheckResults
