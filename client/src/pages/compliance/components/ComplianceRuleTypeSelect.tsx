import type { SupportedRuleType } from '../../../services/complianceService'

const ruleTypes: Array<{ value: SupportedRuleType; label: string }> = [
  { value: 'REQUIRED_SECTION', label: 'Required section' },
  { value: 'MANDATORY_TEXT', label: 'Mandatory text' },
  { value: 'BANNED_TEXT', label: 'Banned text' },
  { value: 'FORMATTING', label: 'Formatting' },
  { value: 'TERMINOLOGY', label: 'Terminology' },
  { value: 'READABILITY', label: 'Readability limit' },
]

type ComplianceRuleTypeSelectProps = {
  value: SupportedRuleType
  onChange: (value: SupportedRuleType) => void
}

function ComplianceRuleTypeSelect({ value, onChange }: ComplianceRuleTypeSelectProps) {
  return (
    <label className="grid gap-2 text-sm font-semibold" htmlFor="rule-type">
      Rule type
      <select
        className="h-11 rounded-lg border border-[#e8e6e8] bg-white px-3 font-normal"
        id="rule-type"
        onChange={(event) => {
          const next = ruleTypes.find((option) => option.value === event.target.value)
          if (next) {
            onChange(next.value)
          }
        }}
        value={value}
      >
        {ruleTypes.map((option) => (
          <option key={option.value} value={option.value}>{option.label}</option>
        ))}
      </select>
    </label>
  )
}

export default ComplianceRuleTypeSelect
