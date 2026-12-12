import { Fragment, useMemo, useState, type ReactNode } from 'react'
import { ArrowDown, ArrowUp, MoveVertical } from 'lucide-react'
import type { DocumentBlockType } from '../../../../entities/common'
import type { ComparisonRow, ComparisonSegment } from '../../../../services/versionControlService'
import formatCommitTime from '../formatCommitTime'

/** Unchanged runs longer than this are folded, keeping one row of context on each side. */
const FOLD_THRESHOLD = 4

type DisplayItem =
  | { kind: 'row', row: ComparisonRow, index: number }
  | { kind: 'fold', key: string, count: number }

/** The parts of a block needed to show it. */
export type ShownBlock = {
  type: DocumentBlockType
  clauseNumber: string | null
  depth: number | null
  text: string
}

const rowTone: Record<ComparisonRow['type'], { before: string, after: string, label: string }> = {
  UNCHANGED: { before: '', after: '', label: '' },
  ADDED: { before: 'bg-[repeating-linear-gradient(135deg,transparent,transparent_6px,rgba(0,0,0,0.03)_6px,rgba(0,0,0,0.03)_12px)]', after: 'bg-emerald-50 border-l-4 border-emerald-500', label: 'Added' },
  DELETED: { before: 'bg-red-50 border-l-4 border-red-500', after: 'bg-[repeating-linear-gradient(135deg,transparent,transparent_6px,rgba(0,0,0,0.03)_6px,rgba(0,0,0,0.03)_12px)]', label: 'Deleted' },
  MODIFIED: { before: 'bg-amber-50/60 border-l-4 border-amber-400', after: 'bg-amber-50/60 border-l-4 border-amber-400', label: 'Modified' },
  MOVED: { before: 'bg-violet-50 border-l-4 border-violet-400', after: 'bg-violet-50 border-l-4 border-violet-400', label: 'Moved' },
}

function Segments({ segments, side }: { segments: ComparisonSegment[], side: 'before' | 'after' }) {
  return (
    <>
      {segments.map((segment, index) => {
        if (segment.type === 'EQUAL') {
          return <Fragment key={index}>{segment.text}</Fragment>
        }
        if (segment.type === 'DELETE' && side === 'before') {
          return <del className="rounded-sm bg-red-200/80 text-red-900 decoration-red-700/60" key={index}>{segment.text}</del>
        }
        if (segment.type === 'INSERT' && side === 'after') {
          return <ins className="rounded-sm bg-emerald-200/80 text-emerald-950 no-underline" key={index}>{segment.text}</ins>
        }
        return null
      })}
    </>
  )
}

/** A block as text, styled by its type and indented by its list depth. */
export function BlockText({ block, segments = null, side = 'after', struck }: {
  block: ShownBlock
  segments?: ComparisonSegment[] | null
  side?: 'before' | 'after'
  struck?: boolean
}) {
  const showNumber = block.clauseNumber && !block.text.trimStart().startsWith(block.clauseNumber)
  const isEmpty = block.text.trim() === ''
  const typeClass = block.type === 'HEADING'
    ? 'font-display text-base font-semibold'
    : block.type === 'TABLE' ? 'font-mono text-xs' : 'text-sm'
  return (
    <p
      className={`whitespace-pre-wrap break-words leading-relaxed ${typeClass} ${struck ? 'text-red-900/80 line-through decoration-red-700/40' : ''}`}
      style={{ paddingLeft: `${(block.depth ?? 0) * 16}px` }}
    >
      {showNumber && <span className="mr-1.5 font-semibold text-[#547462]">{block.clauseNumber}</span>}
      {isEmpty
        ? <span className="italic text-[#9a979d]">(empty paragraph)</span>
        : segments ? <Segments segments={segments} side={side} /> : block.text}
    </p>
  )
}

function changeNote(row: ComparisonRow) {
  if (row.type === 'MODIFIED' && row.formattingOnly) {
    return row.before?.clauseNumber !== row.after?.clauseNumber
      ? `Renumbered ${row.before?.clauseNumber ?? '-'} → ${row.after?.clauseNumber ?? '-'}`
      : 'Formatting changed'
  }
  return rowTone[row.type].label
}

/** Who made a change and why (FR-3.5), for the third column of a comparison. */
export function ChangeAttributionNote({ row }: { row: ComparisonRow }) {
  if (row.type === 'UNCHANGED') {
    return null
  }
  const movedFrom = row.type === 'MOVED' && row.moveRole === 'FROM'
  return (
    <>
      <p className="flex items-center gap-1 font-semibold text-[#3d3b40]">
        {row.type === 'MOVED' && <MoveVertical aria-hidden="true" size={11} />}
        {changeNote(row)}
      </p>
      {row.attribution
        ? (
          <div className="mt-0.5 text-[#77747b]">
            <p>{row.attribution.authorName ?? 'Unknown author'} · {formatCommitTime(row.attribution.createdAt)}</p>
            <p className="line-clamp-3 italic" title={row.attribution.rationale}>“{row.attribution.rationale}”</p>
          </div>
        )
        : !movedFrom && (
          <p className="mt-0.5 text-[#9a979d]">
            {row.type === 'MOVED' ? 'Order changed' : 'Not attributed to a single version'}
          </p>
        )}
    </>
  )
}

type ComparisonTableProps = {
  rows: ComparisonRow[]
  changesOnly: boolean
  /** The index of the row to outline, or -1. */
  currentChange?: number
  registerRow?: (index: number, element: HTMLDivElement | null) => void
  /** The third column of each row; defaults to who made the change and why. */
  renderAside?: (row: ComparisonRow, index: number) => ReactNode
}

/**
 * FR-3.3, FR-3.4: Rows of a side-by-side comparison, with added, deleted, modified and moved content highlighted
 * and long unchanged runs folded.
 */
function ComparisonTable({ rows, changesOnly, currentChange = -1, registerRow, renderAside }: ComparisonTableProps) {
  const [expanded, setExpanded] = useState<Set<string>>(new Set())

  const items = useMemo<DisplayItem[]>(() => {
    const result: DisplayItem[] = []
    let run: number[] = []
    const flush = () => {
      if (run.length === 0) {
        return
      }
      const key = `${run[0]}`
      if (changesOnly) {
        result.push({ kind: 'fold', key, count: run.length })
      } else if (run.length > FOLD_THRESHOLD && !expanded.has(key)) {
        const atStart = run[0] === 0
        const atEnd = run[run.length - 1] === rows.length - 1
        const head = atStart ? [] : [run[0]]
        const tail = atEnd ? [] : [run[run.length - 1]]
        head.forEach((index) => result.push({ kind: 'row', row: rows[index], index }))
        result.push({ kind: 'fold', key, count: run.length - head.length - tail.length })
        tail.forEach((index) => result.push({ kind: 'row', row: rows[index], index }))
      } else {
        run.forEach((index) => result.push({ kind: 'row', row: rows[index], index }))
      }
      run = []
    }
    rows.forEach((row, index) => {
      if (row.type === 'UNCHANGED') {
        run.push(index)
      } else {
        flush()
        result.push({ kind: 'row', row, index })
      }
    })
    flush()
    return result
  }, [changesOnly, expanded, rows])

  return (
    <div className="bg-white">
      {items.map((item) => {
        if (item.kind === 'fold') {
          return changesOnly
            ? <div className="border-b border-black/5 px-5 py-1 text-center text-[11px] text-[#9a979d]" key={`fold-${item.key}`}>{item.count} unchanged</div>
            : (
              <button
                className="block w-full border-b border-black/5 bg-[#faf9f6] py-1.5 text-center text-xs font-semibold text-[#547462] hover:bg-[#eef3ea]"
                key={`fold-${item.key}`}
                onClick={() => setExpanded((current) => new Set(current).add(item.key))}
                type="button"
              >
                Show {item.count} unchanged {item.count === 1 ? 'paragraph' : 'paragraphs'}
              </button>
            )
        }
        const { row, index } = item
        const tone = rowTone[row.type]
        const movedFrom = row.type === 'MOVED' && row.moveRole === 'FROM'
        const movedTo = row.type === 'MOVED' && row.moveRole === 'TO'
        return (
          <div
            className={`grid grid-cols-[1fr_1fr_220px] border-b border-black/5 ${index === currentChange ? 'ring-2 ring-inset ring-[#547462]' : ''}`}
            key={index}
            ref={registerRow ? (element) => registerRow(index, element) : undefined}
          >
            <div className={`min-w-0 px-4 py-2 ${tone.before}`}>
              {row.before && !movedTo && (
                <BlockText block={row.before} segments={row.type === 'MODIFIED' ? row.segments : null} side="before" struck={row.type === 'DELETED'} />
              )}
              {movedTo && (
                <p className="flex items-center gap-1 text-xs font-semibold text-violet-700">
                  <ArrowUp aria-hidden="true" size={12} />
                  Moved here from above
                </p>
              )}
            </div>
            <div className={`min-w-0 px-4 py-2 ${tone.after}`}>
              {row.after && !movedFrom && (
                <BlockText block={row.after} segments={row.type === 'MODIFIED' ? row.segments : null} side="after" />
              )}
              {movedFrom && (
                <p className="flex items-center gap-1 text-xs font-semibold text-violet-700">
                  <ArrowDown aria-hidden="true" size={12} />
                  Moved further down
                </p>
              )}
            </div>
            <div className="min-w-0 border-l border-black/5 px-4 py-2 text-xs">
              {renderAside ? renderAside(row, index) : <ChangeAttributionNote row={row} />}
            </div>
          </div>
        )
      })}
    </div>
  )
}

export default ComparisonTable
