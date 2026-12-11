import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import complianceService, { type ComplianceRuleItem } from '../../services/complianceService'
import type { DocumentSummary } from '../../services/documentService'

type LoadedRules = {
  documentId: string
  document: DocumentSummary | null
  rules: ComplianceRuleItem[]
  error: string
}

function useComplianceRules() {
  const { documentId } = useParams()
  const [loaded, setLoaded] = useState<LoadedRules | null>(null)
  const [actionError, setActionError] = useState('')
  const [pendingRuleId, setPendingRuleId] = useState<string | null>(null)

  useEffect(() => {
    if (!documentId) {
      return
    }

    let isMounted = true
    const targetDocumentId = documentId
    Promise.all([
      complianceService.getManagedDocument(targetDocumentId),
      complianceService.getRules(targetDocumentId),
    ])
      .then(([document, rules]) => {
        if (isMounted) {
          setLoaded({ documentId: targetDocumentId, document, rules, error: '' })
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setLoaded({
            documentId: targetDocumentId,
            document: null,
            rules: [],
            error: requestError instanceof Error ? requestError.message : 'Unable to load compliance rules.',
          })
        }
      })

    return () => {
      isMounted = false
    }
  }, [documentId])

  const current = loaded && loaded.documentId === documentId ? loaded : null

  async function toggleRule(rule: ComplianceRuleItem) {
    if (!documentId || rule.documentId !== documentId) {
      setActionError('This rule does not belong to the selected document.')
      return
    }
    const targetDocumentId = documentId
    setPendingRuleId(rule.id)
    setActionError('')
    try {
      const updatedRule = await complianceService.setRuleEnabled(targetDocumentId, rule.id, !rule.enabled)
      setLoaded((state) => (state && state.documentId === targetDocumentId
        ? {
            ...state,
            rules: state.rules.map((item) => (item.id === updatedRule.id ? updatedRule : item)),
          }
        : state))
    } catch (requestError: unknown) {
      setActionError(requestError instanceof Error ? requestError.message : 'Unable to update the rule.')
    } finally {
      setPendingRuleId(null)
    }
  }

  return {
    documentId,
    document: current?.document ?? null,
    error: !documentId
      ? 'A document is required to manage compliance rules.'
      : current?.error || actionError,
    isLoading: Boolean(documentId && !current),
    pendingRuleId,
    rules: current?.rules ?? [],
    toggleRule,
  }
}

export default useComplianceRules
