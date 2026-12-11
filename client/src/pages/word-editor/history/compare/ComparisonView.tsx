import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { ArrowLeftRight, BadgeCheck, ChevronDown, ChevronUp, Tag as TagIcon, X } from 'lucide-react'
import type { ComparedVersion, CommitHistoryEntry } from '../../../../services/versionControlService'
import formatCommitTime from '../formatCommitTime'
import ComparisonTable from './ComparisonTable'
import useVersionComparison from './useVersionComparison'

type ComparisonViewProps = {
  documentId: string
  fromCommitId: string
  toCommitId: string
  /** Versions to choose from, newest first. */
  versions: CommitHistoryEntry[]
  onChange: (fromCommitId: string, toCommitId: string) => void
  onClose: () => void
}

function versionLabel(entry: CommitHistoryEntry) {
  const rationale = entry.rationale.length > 60 ? `${entry.rationale.slice(0, 57)}...` : entry.rationale
  const marks = [entry.isHead ? 'latest' : null, entry.isApproved ? 'approved' : null, ...entry.tags.map((tag) => tag.name)]
    .filter(Boolean)
  return `${formatCommitTime(entry.createdAt)} · ${rationale || 'No description'}${marks.length ? ` (${marks.join(', ')})` : ''}`
}

function VersionHeader({ version, side }: { version: ComparedVersion | undefined, side: string }) {
  if (!version) {
    return <div className="px-4 py-2 text-xs text-[#77747b]">{side}</div>
  }
  return (
    <div className="min-w-0 px-4 py-2">
      <p className="text-[11px] font-semibold uppercase tracking-wide text-[#77747b]">{side}</p>
      <p className="truncate text-sm font-medium" title={version.rationale}>{version.rationale || 'No description'}</p>
      <p className="flex flex-wrap items-center gap-1.5 text-xs text-[#77747b]">
        {version.authorName ?? 'Unknown author'} · {formatCommitTime(version.createdAt)}
        {version.branchName && <span>· {version.branchName}</span>}
        {version.isApproved && (
          <span className="inline-flex items-center gap-1 rounded-full bg-[#eef3ea] px-1.5 font-semibold text-[#26443c]">
            <BadgeCheck aria-hidden="true" size={11} />
            Approved
          </span>
        )}
        {version.tags.map((tag) => (
          <span className="inline-flex items-center gap-1 rounded-full bg-amber-50 px-1.5 font-semibold text-amber-900" key={tag.id}>
            <TagIcon aria-hidden="true" size={10} />
            {tag.name}
          </span>
        ))}
      </p>
    </div>
  )
}

/**
 * FR-3.3, FR-3.4, FR-3.5: Two versions side by side at paragraph and clause level. Added, deleted, modified and
 * moved content is highlighted, modified text shows the changed words, and each change shows who made it and why.
 */
function ComparisonView({ documentId, fromCommitId, toCommitId, versions, onChange, onClose }: ComparisonViewProps) {
  const { isLoading, error, comparison } = useVersionComparison(documentId, fromCommitId, toCommitId)
  const [changesOnly, setChangesOnly] = useState(false)
  const [currentChange, setCurrentChange] = useState(-1)
  const rowRefs = useRef(new Map<number, HTMLDivElement>())

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose()
      }
    }
    document.addEventListener('keydown', onKeyDown)
    return () => document.removeEventListener('keydown', onKeyDown)
  }, [onClose])

  const rows = useMemo(() => comparison?.rows ?? [], [comparison])
  const changeIndexes = useMemo(
    () => rows.flatMap((row, index) => (row.type === 'UNCHANGED' || row.moveRole === 'FROM' ? [] : [index])),
    [rows],
  )

  const registerRow = useCallback((index: number, element: HTMLDivElement | null) => {
    if (element) {
      rowRefs.current.set(index, element)
    } else {
      rowRefs.current.delete(index)
    }
  }, [])

  const goToChange = useCallback((direction: 1 | -1) => {
    if (changeIndexes.length === 0) {
      return
    }
    const position = changeIndexes.indexOf(currentChange)
    const next = position < 0
      ? (direction === 1 ? 0 : changeIndexes.length - 1)
      : (position + direction + changeIndexes.length) % changeIndexes.length
    const rowIndex = changeIndexes[next]
    setCurrentChange(rowIndex)
    rowRefs.current.get(rowIndex)?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }, [changeIndexes, currentChange])

  const versionOptions = useMemo(() => {
    const known = new Set(versions.map((entry) => entry.id))
    const extra = [fromCommitId, toCommitId].filter((id, index, all) => !known.has(id) && all.indexOf(id) === index)
    return { known: versions, extra }
  }, [fromCommitId, toCommitId, versions])

  const summary = comparison?.summary
  const select = 'min-w-0 max-w-[340px] flex-1 rounded-md border border-black/15 bg-white px-2 py-1.5 text-xs outline-none focus:border-[#547462]'

  function renderOptions() {
    return (
      <>
        {versionOptions.extra.map((id) => {
          const version = comparison && (comparison.from.commitId === id ? comparison.from : comparison.to.commitId === id ? comparison.to : null)
          return (
            <option key={id} value={id}>
              {version ? `${formatCommitTime(version.createdAt)} · ${version.rationale}` : 'Selected version'}
            </option>
          )
        })}
        {versionOptions.known.map((entry) => <option key={entry.id} value={entry.id}>{versionLabel(entry)}</option>)}
      </>
    )
  }

  return (
    <div aria-labelledby="compare-title" aria-modal="true" className="fixed inset-0 z-50 flex flex-col bg-[#f7f6f2]" role="dialog">
      <div className="flex shrink-0 flex-wrap items-center gap-3 border-b border-black/10 bg-white px-5 py-3">
        <h2 className="font-display text-lg font-semibold" id="compare-title">Compare versions</h2>
        <div className="flex min-w-0 flex-1 items-center gap-2">
          <select aria-label="Older version" className={select} onChange={(event) => onChange(event.target.value, toCommitId)} value={fromCommitId}>
            {renderOptions()}
          </select>
          <button
            aria-label="Swap versions"
            className="rounded-md p-1.5 text-[#5d5a60] hover:bg-black/5"
            onClick={() => onChange(toCommitId, fromCommitId)}
            title="Swap versions"
            type="button"
          >
            <ArrowLeftRight aria-hidden="true" size={15} />
          </button>
          <select aria-label="Newer version" className={select} onChange={(event) => onChange(fromCommitId, event.target.value)} value={toCommitId}>
            {renderOptions()}
          </select>
        </div>
        <label className="flex items-center gap-1.5 text-xs font-semibold text-[#3d3b40]">
          <input checked={changesOnly} onChange={(event) => setChangesOnly(event.target.checked)} type="checkbox" />
          Changes only
        </label>
        <div className="flex items-center gap-1">
          <button
            aria-label="Previous change"
            className="rounded-md p-1.5 text-[#5d5a60] hover:bg-black/5 disabled:opacity-40"
            disabled={changeIndexes.length === 0}
            onClick={() => goToChange(-1)}
            title="Previous change"
            type="button"
          >
            <ChevronUp aria-hidden="true" size={16} />
          </button>
          <button
            aria-label="Next change"
            className="rounded-md p-1.5 text-[#5d5a60] hover:bg-black/5 disabled:opacity-40"
            disabled={changeIndexes.length === 0}
            onClick={() => goToChange(1)}
            title="Next change"
            type="button"
          >
            <ChevronDown aria-hidden="true" size={16} />
          </button>
        </div>
        <button aria-label="Close comparison" className="rounded-md p-1.5 text-[#77747b] hover:bg-black/5 hover:text-[#242328]" onClick={onClose} type="button">
          <X aria-hidden="true" size={18} />
        </button>
      </div>

      {summary && (
        <div className="flex shrink-0 flex-wrap items-center gap-2 border-b border-black/10 bg-white px-5 py-2 text-xs font-semibold" role="status">
          <span className="rounded-full bg-emerald-50 px-2 py-0.5 text-emerald-800">{summary.added} added</span>
          <span className="rounded-full bg-red-50 px-2 py-0.5 text-red-800">{summary.deleted} deleted</span>
          <span className="rounded-full bg-amber-50 px-2 py-0.5 text-amber-900">{summary.modified} modified</span>
          <span className="rounded-full bg-violet-50 px-2 py-0.5 text-violet-800">{summary.moved} moved</span>
          <span className="text-[#77747b]">{summary.unchanged} unchanged</span>
          {comparison && !comparison.fromIsAncestor && (
            <span className="ml-2 font-normal text-[#77747b]">
              The left version is not in the right version&apos;s history, so changes that came from its side show no author.
            </span>
          )}
        </div>
      )}

      <div className="grid shrink-0 grid-cols-[1fr_1fr_220px] border-b border-black/10 bg-white">
        <VersionHeader side="Older version" version={comparison?.from} />
        <VersionHeader side="Newer version" version={comparison?.to} />
        <div className="px-4 py-2 text-[11px] font-semibold uppercase tracking-wide text-[#77747b]">Changed by</div>
      </div>

      <div className="min-h-0 flex-1 overflow-y-auto">
        {isLoading && <p className="p-6 text-sm text-[#77747b]">Comparing versions...</p>}
        {error && <p className="m-5 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{error}</p>}
        {!isLoading && comparison && changeIndexes.length === 0 && (
          <p className="px-5 pt-4 text-sm text-[#77747b]">These versions have the same content.</p>
        )}
        {!isLoading && comparison && (
          <ComparisonTable
            changesOnly={changesOnly}
            currentChange={currentChange}
            registerRow={registerRow}
            rows={rows}
          />
        )}
      </div>
    </div>
  )
}

export default ComparisonView
