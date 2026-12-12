import { useEffect, useState } from 'react'
import type { AuditorView, ComplianceReport } from '../../entities/audit'
import auditService from '../../services/auditService'
import formatCommitTime from '../word-editor/history/formatCommitTime'
import ComplianceReportView from './ComplianceReportView'
import ExportButtons from './ExportButtons'
import { cardClass, fieldClass } from './styles'

type LoadedReport = { commitId: string, report: ComplianceReport | null, error: string }

function messageOf(error: unknown) {
  return error instanceof Error ? error.message : 'Unable to load the report.'
}

/** FR-7.5, FR-7.6, FR-7.7 in the document settings: the compliance report of any version. */
function ComplianceReportSection({ documentId }: { documentId: string }) {
  const [view, setView] = useState<AuditorView | null>(null)
  const [viewError, setViewError] = useState('')
  const [chosenId, setChosenId] = useState('')
  const [loaded, setLoaded] = useState<LoadedReport | null>(null)
  const versions = view?.versions ?? []
  // The approved version is the one most often reported on.
  const commitId = chosenId || (versions.find((version) => version.isApproved) ?? versions[0])?.commitId || ''

  useEffect(() => {
    let cancelled = false
    auditService.getAuditorView(documentId)
      .then((result) => !cancelled && setView(result))
      .catch((error: unknown) => !cancelled && setViewError(messageOf(error)))
    return () => {
      cancelled = true
    }
  }, [documentId])

  useEffect(() => {
    if (!commitId) {
      return undefined
    }
    let cancelled = false
    auditService.generateComplianceReport(documentId, commitId)
      .then((report) => !cancelled && setLoaded({ commitId, report, error: '' }))
      .catch((error: unknown) => !cancelled && setLoaded({ commitId, report: null, error: messageOf(error) }))
    return () => {
      cancelled = true
    }
  }, [documentId, commitId])

  const current = loaded?.commitId === commitId ? loaded : null
  const error = viewError || current?.error

  return (
    <section aria-labelledby="report-heading" className={cardClass}>
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="max-w-xl">
          <h2 className="font-display text-xl font-semibold" id="report-heading">Compliance report</h2>
          <p className="mt-2 text-sm leading-6 text-[#77747b]">
            Who approved a version and when, how it came about, and its compliance results at that time.
          </p>
        </div>
        {current?.report && (
          <ExportButtons label="the report" onExport={(format) => auditService.exportReport(documentId, commitId, format)} />
        )}
      </div>
      {versions.length > 0 && (
        <label className="mt-6 grid gap-1.5 text-xs font-semibold">
          Version
          <select className={fieldClass} onChange={(event) => setChosenId(event.target.value)} value={commitId}>
            {versions.map((version) => (
              <option key={version.commitId} value={version.commitId}>
                {version.isApproved ? 'Approved: ' : ''}{version.rationale} ({version.branchName ?? 'deleted branch'},
                {' '}{formatCommitTime(version.createdAt)})
              </option>
            ))}
          </select>
        </label>
      )}
      {error && <p className="mt-6 text-sm text-red-700" role="alert">{error}</p>}
      {!error && !current && <p className="mt-6 text-sm text-[#77747b]">Generating the report...</p>}
      {current?.report && <ComplianceReportView report={current.report} />}
    </section>
  )
}

export default ComplianceReportSection
