type ComplianceResultsTabButtonProps = {
  active: boolean
  label: string
  onClick: () => void
}

function ComplianceResultsTabButton({ active, label, onClick }: ComplianceResultsTabButtonProps) {
  return (
    <button
      aria-pressed={active}
      className={`rounded-lg px-4 py-2.5 text-sm font-semibold transition ${active ? 'bg-[#26443c] text-white' : 'bg-white text-[#547462] hover:bg-[#f3f7ef]'}`}
      onClick={onClick}
      type="button"
    >
      {label}
    </button>
  )
}

export default ComplianceResultsTabButton
