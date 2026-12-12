type TerminologyFieldsProps = {
  preferredTerm: string
  alternatives: string
  onPreferredTermChange: (value: string) => void
  onAlternativesChange: (value: string) => void
}

function TerminologyFields({
  preferredTerm,
  alternatives,
  onPreferredTermChange,
  onAlternativesChange,
}: TerminologyFieldsProps) {
  return (
    <div className="grid gap-4">
      <label className="grid gap-2 text-sm font-semibold" htmlFor="preferred-term">
        Preferred term
        <input
          className="h-11 rounded-lg border border-[#e8e6e8] px-3 font-normal"
          id="preferred-term"
          maxLength={500}
          onChange={(event) => onPreferredTermChange(event.target.value)}
          required
          value={preferredTerm}
        />
      </label>
      <label className="grid gap-2 text-sm font-semibold" htmlFor="term-alternatives">
        Disallowed alternatives
        <input
          className="h-11 rounded-lg border border-[#e8e6e8] px-3 font-normal"
          id="term-alternatives"
          onChange={(event) => onAlternativesChange(event.target.value)}
          placeholder="legacy term, outdated wording"
          required
          value={alternatives}
        />
        <span className="text-xs font-normal text-[#77747b]">Separate terms with commas.</span>
      </label>
    </div>
  )
}

export default TerminologyFields
