import { useState } from 'react'
import { Download } from 'lucide-react'
import type { ReportFormat } from '../../entities/audit'

type ExportButtonsProps = {
  label: string
  onExport: (format: ReportFormat) => Promise<void>
}

/** FR-7.6: PDF and CSV downloads. */
function ExportButtons({ label, onExport }: ExportButtonsProps) {
  const [pending, setPending] = useState<ReportFormat | null>(null)
  const [error, setError] = useState('')

  async function run(format: ReportFormat) {
    setPending(format)
    setError('')
    try {
      await onExport(format)
    } catch (exportError: unknown) {
      setError(exportError instanceof Error ? exportError.message : 'Unable to export. Please try again.')
    } finally {
      setPending(null)
    }
  }

  return (
    <div>
      <div className="flex gap-2">
        {(['PDF', 'CSV'] as const).map((format) => (
          <button
            aria-label={`Export ${label} as ${format}`}
            className="inline-flex items-center gap-1.5 rounded-lg border border-black/10 px-3 py-2 text-xs font-semibold text-[#48454b] hover:bg-[#f7f6f2] disabled:opacity-60"
            disabled={pending !== null}
            key={format}
            onClick={() => void run(format)}
            type="button"
          >
            <Download aria-hidden="true" size={14} />
            {pending === format ? 'Exporting...' : format}
          </button>
        ))}
      </div>
      {error && <p className="mt-2 text-sm text-red-700" role="alert">{error}</p>}
    </div>
  )
}

export default ExportButtons
