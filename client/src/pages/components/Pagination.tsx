type PaginationProps = {
  /** Counted from 0. */
  page: number
  totalPages: number
  isLoading?: boolean
  label: string
  onChange: (page: number) => void
}

function Pagination({ page, totalPages, isLoading = false, label, onChange }: PaginationProps) {
  if (totalPages <= 1 && page === 0) {
    return null
  }

  const button = 'rounded-lg border border-[#e8e6e8] bg-white px-4 py-2 text-sm font-semibold text-[#48454b] transition hover:bg-[#f7f6f2] disabled:cursor-not-allowed disabled:opacity-50'
  return (
    <nav aria-label={label} className="mt-6 flex items-center justify-center gap-4">
      <button className={button} disabled={isLoading || page === 0} onClick={() => onChange(page - 1)} type="button">
        Previous
      </button>
      <span aria-live="polite" className="text-sm text-[#77747b]">Page {page + 1} of {Math.max(totalPages, page + 1)}</span>
      <button className={button} disabled={isLoading || page + 1 >= totalPages} onClick={() => onChange(page + 1)} type="button">
        Next
      </button>
    </nav>
  )
}

export default Pagination
