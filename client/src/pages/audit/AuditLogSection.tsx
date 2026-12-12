import type { AuditEntry } from '../../entities/audit'
import formatCommitTime from '../word-editor/history/formatCommitTime'
import AuditLogFilters from './AuditLogFilters'
import ExportButtons from './ExportButtons'
import IntegrityCheck from './IntegrityCheck'
import { cardClass, wordsOf } from './styles'
import useAuditLog from './useAuditLog'

function AuditEntryRow({ entry }: { entry: AuditEntry }) {
  return (
    <li className="grid gap-x-6 gap-y-1 py-3 text-sm sm:grid-cols-[170px_minmax(0,1fr)]">
      <div className="text-xs leading-5 text-[#77747b]">
        <time dateTime={entry.occurredAt}>{formatCommitTime(entry.occurredAt)}</time>
        <p title={`Hash: ${entry.entryHash}`}>Entry #{entry.sequence}</p>
      </div>
      <div className="min-w-0">
        <p className="flex flex-wrap items-center gap-x-2 gap-y-1">
          <span className="font-semibold" title={entry.actorEmail ?? undefined}>{entry.actorName}</span>
          <span className="rounded-full bg-[#f1edf8] px-2 py-0.5 text-xs text-[#5b4388]">{wordsOf(entry.action)}</span>
          {entry.result !== 'SUCCESS' && (
            <span className="rounded-full bg-red-50 px-2 py-0.5 text-xs font-semibold text-red-700">{wordsOf(entry.result)}</span>
          )}
        </p>
        <p className="mt-1 break-words text-[#48454b]">{entry.summary}</p>
        {entry.commitId && (
          <p className="text-xs text-[#77747b]" title={entry.versionRationale ?? undefined}>
            Version <code>{entry.commitId.slice(0, 8)}</code>
          </p>
        )}
      </div>
    </li>
  )
}

/** FR-7.1, FR-7.4, FR-7.6, FR-7.7 in the document settings: the read-only audit log. */
function AuditLogSection({ documentId }: { documentId: string }) {
  const log = useAuditLog(documentId)

  return (
    <div className="space-y-6">
      <section aria-labelledby="audit-log-heading" className={cardClass}>
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="max-w-xl">
            <h2 className="font-display text-xl font-semibold" id="audit-log-heading">Audit log</h2>
            <p className="mt-2 text-sm leading-6 text-[#77747b]">
              Who did what on this document, newest first. Nobody can change or delete entries. Exports contain every entry
              that matches the filters.
            </p>
          </div>
          <ExportButtons label="the audit log" onExport={log.exportLog} />
        </div>
        <AuditLogFilters actors={log.actors} filter={log.filter} onChange={log.setFilter} />
        {log.error && <p className="mt-6 text-sm text-red-700" role="alert">{log.error}</p>}
        {log.isLoading && log.entries.length === 0 && <p className="mt-6 text-sm text-[#77747b]">Loading the audit log...</p>}
        {!log.isLoading && !log.error && log.entries.length === 0 && (
          <p className="mt-6 text-sm text-[#77747b]">No entries match these filters.</p>
        )}
        <ol aria-busy={log.isLoading} className={`mt-4 divide-y divide-black/10 ${log.isLoading ? 'opacity-60' : ''}`}>
          {log.entries.map((entry) => <AuditEntryRow entry={entry} key={entry.id} />)}
        </ol>
        {log.hasMore && (
          <button
            className="mt-4 rounded-lg border border-black/10 px-4 py-2.5 text-sm font-semibold text-[#48454b] hover:bg-[#f7f6f2] disabled:opacity-60"
            disabled={log.isLoading || log.isLoadingMore}
            onClick={() => void log.loadMore()}
            type="button"
          >
            {log.isLoadingMore ? 'Loading...' : 'Show older entries'}
          </button>
        )}
      </section>
      <IntegrityCheck documentId={documentId} />
    </div>
  )
}

export default AuditLogSection
