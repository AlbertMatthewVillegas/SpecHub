type Formatting = 'UPPERCASE_HEADINGS' | 'CLAUSE_NUMBERING'

type FormattingFieldsProps = {
  value: Formatting
  onChange: (value: Formatting) => void
}

function FormattingFields({ value, onChange }: FormattingFieldsProps) {
  return (
    <label className="grid gap-2 text-sm font-semibold" htmlFor="formatting-rule">
      Formatting check
      <select
        className="h-11 rounded-lg border border-[#e8e6e8] bg-white px-3 font-normal"
        id="formatting-rule"
        onChange={(event) => {
          if (event.target.value === 'UPPERCASE_HEADINGS' || event.target.value === 'CLAUSE_NUMBERING') {
            onChange(event.target.value)
          }
        }}
        value={value}
      >
        <option value="UPPERCASE_HEADINGS">Headings use uppercase text</option>
        <option value="CLAUSE_NUMBERING">Every clause has a clause number</option>
      </select>
    </label>
  )
}

export default FormattingFields
