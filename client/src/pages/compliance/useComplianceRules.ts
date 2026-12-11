import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import complianceService, { type ComplianceRuleItem } from '../../services/complianceService'
import type { DocumentSummary } from '../../services/documentService'

function useComplianceRules() {
  const { documentId } = useParams()
  const navigate = useNavigate()
  const [documents, setDocuments] = useState<DocumentSummary[]>([])
  const [rules, setRules] = useState<ComplianceRuleItem[]>([])
  const [rulesDocumentId, setRulesDocumentId] = useState<string | null>(null)
  const [error, setError] = useState('')
  const [isLoadingDocuments, setIsLoadingDocuments] = useState(true)
  const [pendingRuleId, setPendingRuleId] = useState<string | null>(null)

  useEffect(() => {
    let isMounted = true
    complianceService.getManagedDocuments()
      .then((result) => {
        if (isMounted) {
          setDocuments(result)
          if (documentId && !result.some((document) => document.id === documentId)) {
            setError('You do not have a Compliance Officer or Administrator role on this document.')
          }
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setError(requestError instanceof Error ? requestError.message : 'Unable to load compliance documents.')
        }
      })
      .finally(() => {
        if (isMounted) {
          setIsLoadingDocuments(false)
        }
      })

    return () => {
      isMounted = false
    }
  }, [documentId])

  useEffect(() => {
    if (!documentId || !documents.some((document) => document.id === documentId)) {
      return
    }

    let isMounted = true
    const targetDocumentId = documentId
    complianceService.getRules(targetDocumentId)
      .then((result) => {
        if (isMounted) {
          setRules(result)
          setRulesDocumentId(targetDocumentId)
          setError('')
        }
      })
      .catch((requestError: unknown) => {
        if (isMounted) {
          setError(requestError instanceof Error ? requestError.message : 'Unable to load compliance rules.')
        }
      })

    return () => {
      isMounted = false
    }
  }, [documentId, documents])

  async function toggleRule(rule: ComplianceRuleItem) {
    setPendingRuleId(rule.id)
    setError('')
    try {
      const updatedRule = await complianceService.setRuleEnabled(rule.id, !rule.enabled)
      setRules((currentRules) => currentRules.map((current) => (
        current.id === updatedRule.id ? updatedRule : current
      )))
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to update the rule.')
    } finally {
      setPendingRuleId(null)
    }
  }

  function selectDocument(selectedDocumentId: string) {
    setError('')
    navigate(`/compliance/${encodeURIComponent(selectedDocumentId)}/rules`)
  }

  const isSelectedDocumentManaged = documents.some((document) => document.id === documentId)

  return {
    documentId,
    documents,
    error,
    isLoadingDocuments,
    isLoadingRules: Boolean(documentId && isSelectedDocumentManaged && rulesDocumentId !== documentId),
    pendingRuleId,
    rules: rulesDocumentId === documentId ? rules : [],
    selectDocument,
    toggleRule,
  }
}

export default useComplianceRules
