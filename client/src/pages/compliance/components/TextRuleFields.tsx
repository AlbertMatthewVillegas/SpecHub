type TextRuleFieldsProps = {
  value: string
  label: string
  onChange: (value: string) => void
}

function TextRuleFields({ value, label, onChange }: TextRuleFieldsProps) {
  return (
    <label className="grid gap-2 text-sm font-semibold" htmlFor="rule-text">
      {label}
      <textarea
        className="min-h-28 rounded-lg border border-[#e8e6e8] px-3 py-2 font-normal"
        id="rule-text"
        maxLength={500}
        onChange={(event) => onChange(event.target.value)}
        required
        value={value}
      />
    </label>
  )
}

export default TextRuleFields
