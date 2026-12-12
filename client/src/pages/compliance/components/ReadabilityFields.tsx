type ReadabilityFieldsProps = {
  value: string
  onChange: (value: string) => void
}

function ReadabilityFields({ value, onChange }: ReadabilityFieldsProps) {
  return (
    <label className="grid gap-2 text-sm font-semibold" htmlFor="max-grade-level">
      Maximum reading grade level
      <input
        className="h-11 rounded-lg border border-[#e8e6e8] px-3 font-normal"
        id="max-grade-level"
        max="20"
        min="0"
        onChange={(event) => onChange(event.target.value)}
        required
        type="number"
        value={value}
      />
      <span className="text-xs font-normal text-[#77747b]">Uses a Flesch-Kincaid grade-level estimate.</span>
    </label>
  )
}

export default ReadabilityFields
