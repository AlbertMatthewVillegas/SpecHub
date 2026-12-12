type RequiredSectionFieldsProps = {
  value: string
  onChange: (value: string) => void
}

function RequiredSectionFields({ value, onChange }: RequiredSectionFieldsProps) {
  return (
    <label className="grid gap-2 text-sm font-semibold" htmlFor="required-heading">
      Required heading
      <input
        className="h-11 rounded-lg border border-[#e8e6e8] px-3 font-normal"
        id="required-heading"
        maxLength={500}
        onChange={(event) => onChange(event.target.value)}
        required
        value={value}
      />
      <span className="text-xs font-normal text-[#77747b]">The heading must appear as a document heading.</span>
    </label>
  )
}

export default RequiredSectionFields
