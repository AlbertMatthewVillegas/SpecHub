import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate, useParams } from 'react-router'
import complianceService, {
  type ComplianceRuleInput,
  type SupportedRuleType,
} from '../../services/complianceService'
import type { DocumentSummary } from '../../services/documentService'
import type { RuleConfigDraft } from './components/RuleConfigFields'

const emptyConfig: RuleConfigDraft = {
  heading: '',
  text: '',
  format: 'UPPERCASE_HEADINGS',
  preferredTerm: '',
  alternatives: '',
  maxGradeLevel: '12',
}

function configDraft(value: Record<string, unknown>): RuleConfigDraft {
  const alternatives = Array.isArray(value.alternatives)
    ? value.alternatives.filter((item): item is string => typeof item === 'string').join(', ')
    : ''
  return {
    heading: typeof value.heading === 'string' ? value.heading : '',
    text: typeof value.text === 'string' ? value.text : '',
    format: value.format === 'CLAUSE_NUMBERING' ? 'CLAUSE_NUMBERING' : 'UPPERCASE_HEADINGS',
    preferredTerm: typeof value.preferredTerm === 'string' ? value.preferredTerm : '',
    alternatives,
    maxGradeLevel: typeof value.maxGradeLevel === 'number' ? String(value.maxGradeLevel) : '12',
  }
}

function useComplianceRuleEditor() {
  const { documentId, ruleId } = useParams()
  const navigate = useNavigate()
  const [document, setDocument] = useState<DocumentSummary | null>(null)
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [type, setType] = useState<SupportedRuleType>('REQUIRED_SECTION')
  const [severity, setSeverity] = useState<'GATING' | 'ADVISORY'>('GATING')
  const [config, setConfig] = useState<RuleConfigDraft>(emptyConfig)
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    if (!documentId) {
      return
    }

    let isMounted = true
    const targetDocumentId = documentId
    async function loadEditor() {
      try {
        const managedDocuments = await complianceService.getManagedDocuments()
        const managedDocument = managedDocuments.find((item) => item.id === targetDocumentId)
        if (!managedDocument) {
          throw new Error('You do not have a Compliance Officer or Administrator role on this document.')
        }
        const ruleList = ruleId ? await complianceService.getRules(targetDocumentId) : []
        const rule = ruleId ? ruleList.find((item) => item.id === ruleId) : undefined
        if (ruleId && !rule) {
          throw new Error('The compliance rule could not be found.')
        }
        if (isMounted) {
          setDocument(managedDocument)
          if (rule) {
            setName(rule.name)
            setDescription(rule.description)
            setType(rule.type)
            setSeverity(rule.severity)
            setConfig(configDraft(rule.config))
          }
        }
      } catch (requestError: unknown) {
        if (isMounted) {
          setError(requestError instanceof Error ? requestError.message : 'Unable to load the compliance rule.')
        }
      } finally {
        if (isMounted) {
          setIsLoading(false)
        }
      }
    }

    void loadEditor()
    return () => {
      isMounted = false
    }
  }, [documentId, ruleId])

  async function saveRule(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!documentId) {
      setError('A document is required to save this rule.')
      return
    }

    const ruleConfig: Record<string, unknown> = {}
    if (type === 'REQUIRED_SECTION') {
      ruleConfig.heading = config.heading
    } else if (type === 'MANDATORY_TEXT' || type === 'BANNED_TEXT') {
      ruleConfig.text = config.text
    } else if (type === 'FORMATTING') {
      ruleConfig.format = config.format
    } else if (type === 'TERMINOLOGY') {
      ruleConfig.preferredTerm = config.preferredTerm
      ruleConfig.alternatives = config.alternatives.split(',').map((term) => term.trim()).filter(Boolean)
    } else {
      ruleConfig.maxGradeLevel = Number(config.maxGradeLevel)
    }

    const input: ComplianceRuleInput = { name, description, type, severity, config: ruleConfig }
    setError('')
    setIsSaving(true)
    try {
      if (ruleId) {
        await complianceService.updateComplianceRule(ruleId, input)
      } else {
        await complianceService.createComplianceRule(documentId, input)
      }
      navigate(`/compliance/${encodeURIComponent(documentId)}/rules`)
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to save the compliance rule.')
    } finally {
      setIsSaving(false)
    }
  }

  return {
    config,
    description,
    document,
    error: !documentId ? 'A document is required to manage a compliance rule.' : error,
    isLoading: documentId ? isLoading : false,
    isSaving,
    name,
    ruleId,
    saveRule,
    setConfig,
    setDescription,
    setName,
    setSeverity,
    setType,
    severity,
    type,
  }
}

export default useComplianceRuleEditor
