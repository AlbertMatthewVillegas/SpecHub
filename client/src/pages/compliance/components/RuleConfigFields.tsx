import type { SupportedRuleType } from '../../../services/complianceService'
import FormattingFields from './FormattingFields'
import ReadabilityFields from './ReadabilityFields'
import RequiredSectionFields from './RequiredSectionFields'
import TextRuleFields from './TextRuleFields'
import TerminologyFields from './TerminologyFields'

export type RuleConfigDraft = {
  heading: string
  text: string
  format: 'UPPERCASE_HEADINGS' | 'CLAUSE_NUMBERING'
  preferredTerm: string
  alternatives: string
  maxGradeLevel: string
}

type RuleConfigFieldsProps = {
  type: SupportedRuleType
  draft: RuleConfigDraft
  onChange: (draft: RuleConfigDraft) => void
}

function RuleConfigFields({ type, draft, onChange }: RuleConfigFieldsProps) {
  if (type === 'REQUIRED_SECTION') {
    return <RequiredSectionFields onChange={(heading) => onChange({ ...draft, heading })} value={draft.heading} />
  }
  if (type === 'MANDATORY_TEXT' || type === 'BANNED_TEXT') {
    const label = type === 'MANDATORY_TEXT' ? 'Text that must appear' : 'Text that must not appear'
    return <TextRuleFields label={label} onChange={(text) => onChange({ ...draft, text })} value={draft.text} />
  }
  if (type === 'FORMATTING') {
    return <FormattingFields onChange={(format) => onChange({ ...draft, format })} value={draft.format} />
  }
  if (type === 'TERMINOLOGY') {
    return (
      <TerminologyFields
        alternatives={draft.alternatives}
        onAlternativesChange={(alternatives) => onChange({ ...draft, alternatives })}
        onPreferredTermChange={(preferredTerm) => onChange({ ...draft, preferredTerm })}
        preferredTerm={draft.preferredTerm}
      />
    )
  }
  return <ReadabilityFields onChange={(maxGradeLevel) => onChange({ ...draft, maxGradeLevel })} value={draft.maxGradeLevel} />
}

export default RuleConfigFields
