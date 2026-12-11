import { useState } from 'react'
import { Check, ChevronDown, ChevronRight, Pencil, Plus, Trash2 } from 'lucide-react'
import type { ConflictResolutionChoice, DocumentBlockType } from '../../entities/common'
import type { ConflictBlock, MergeConflict } from '../../services/changeRequestService'
import type { DocumentBlockInput } from '../../services/documentService'
import { BlockText } from '../word-editor/history/compare/ComparisonTable'
import formatCommitTime from '../word-editor/history/formatCommitTime'

const blockTypes: { value: DocumentBlockType, label: string }[] = [
  { value: 'HEADING', label: 'Heading' },
  { value: 'CLAUSE', label: 'Clause' },
  { value: 'PARAGRAPH', label: 'Paragraph' },
  { value: 'TABLE', label: 'Table' },
]

const resolutionLabels: Record<ConflictResolutionChoice, string> = {
  KEEP_THEIRS: 'Kept theirs',
  KEEP_MINE: 'Kept mine',
  MANUAL_EDIT: 'Edited manually',
}

type ConflictCardProps = {
  conflict: MergeConflict
  number: number
  sourceBranchName: string
  targetBranchName: string
  canResolve: boolean
  isBusy: boolean
  onResolve: (choice: ConflictResolutionChoice, blocks?: DocumentBlockInput[]) => Promise<boolean>
}

function Blocks({ blocks, empty }: { blocks: ConflictBlock[], empty: string }) {
  if (blocks.length === 0) {
    return <p className="text-sm italic text-[#9a979d]">{empty}</p>
  }
  return (
    <div className="space-y-1.5">
      {blocks.map((block, index) => <BlockText block={block} key={block.id ?? index} />)}
    </div>
  )
}

function toInput(block: ConflictBlock): DocumentBlockInput {
  return { type: block.type, text: block.text, clauseNumber: block.clauseNumber, depth: block.depth, editor: null }
}

/** FR-4.3: One conflict: both versions side by side, what they started from, and how it was resolved. */
function ConflictCard({ conflict, number, sourceBranchName, targetBranchName, canResolve, isBusy, onResolve }: ConflictCardProps) {
  const [showBase, setShowBase] = useState(false)
  const [draft, setDraft] = useState<DocumentBlockInput[] | null>(null)
  const resolved = conflict.resolution !== null

  function startEditing() {
    const start = conflict.resolvedBlocks ?? (conflict.source.length > 0 ? conflict.source : conflict.target)
    setDraft(start.length > 0 ? start.map(toInput) : [{ type: 'PARAGRAPH', text: '', clauseNumber: null, depth: null, editor: null }])
  }

  function updateRow(index: number, change: Partial<DocumentBlockInput>) {
    setDraft((rows) => rows?.map((row, at) => (at === index ? { ...row, ...change } : row)) ?? null)
  }

  async function saveDraft() {
    if (draft && await onResolve('MANUAL_EDIT', draft.filter((row) => row.text.trim() !== ''))) {
      setDraft(null)
    }
  }

  const button = 'inline-flex items-center gap-1.5 rounded-md border border-black/15 bg-white px-3 py-1.5 text-xs font-semibold text-[#3d3b40] hover:bg-[#eef3ea] disabled:opacity-50'
  const chosen = (choice: ConflictResolutionChoice) => conflict.resolution === choice ? 'border-[#547462] bg-[#eef3ea]' : ''

  return (
    <article className={`overflow-hidden rounded-xl border bg-white ${resolved ? 'border-black/10' : 'border-amber-300'}`}>
      <header className="flex flex-wrap items-center gap-2 border-b border-black/10 px-4 py-2.5">
        <h3 className="font-semibold">Conflict {number}</h3>
        {resolved
          ? (
            <span className="inline-flex items-center gap-1 rounded-full bg-[#eef3ea] px-2 py-0.5 text-xs font-semibold text-[#26443c]">
              <Check aria-hidden="true" size={12} />
              {resolutionLabels[conflict.resolution!]}
            </span>
          )
          : <span className="rounded-full bg-amber-50 px-2 py-0.5 text-xs font-semibold text-amber-900">Needs a decision</span>}
        {resolved && conflict.resolvedAt && (
          <span className="text-xs text-[#77747b]">by {conflict.resolvedByName ?? 'unknown'} {formatCommitTime(conflict.resolvedAt)}</span>
        )}
      </header>

      <div className="grid gap-px bg-black/10 md:grid-cols-2">
        <section className="bg-white p-4">
          <p className="mb-2 text-[11px] font-semibold uppercase tracking-wide text-sky-800">
            Theirs · <span className="font-mono normal-case">{targetBranchName}</span>
          </p>
          <Blocks blocks={conflict.target} empty="Deleted on this branch" />
        </section>
        <section className="bg-white p-4">
          <p className="mb-2 text-[11px] font-semibold uppercase tracking-wide text-[#547462]">
            Mine · <span className="font-mono normal-case">{sourceBranchName}</span>
          </p>
          <Blocks blocks={conflict.source} empty="Deleted on this branch" />
        </section>
      </div>

      <div className="border-t border-black/10 px-4 py-2">
        <button
          aria-expanded={showBase}
          className="inline-flex items-center gap-1 text-xs font-semibold text-[#5d5a60] hover:text-[#242328]"
          onClick={() => setShowBase(!showBase)}
          type="button"
        >
          {showBase ? <ChevronDown aria-hidden="true" size={13} /> : <ChevronRight aria-hidden="true" size={13} />}
          Before either change
        </button>
        {showBase && <div className="mt-2 rounded-md bg-[#faf9f6] p-3"><Blocks blocks={conflict.base} empty="Neither branch had this content" /></div>}
      </div>

      {resolved && conflict.resolvedBlocks && draft === null && (
        <div className="border-t border-black/10 bg-[#f6f9f4] px-4 py-3">
          <p className="mb-2 text-[11px] font-semibold uppercase tracking-wide text-[#26443c]">The merge will use</p>
          <Blocks blocks={conflict.resolvedBlocks} empty="Nothing: the content is removed" />
        </div>
      )}

      {draft !== null && (
        <div className="space-y-2 border-t border-black/10 bg-[#faf9f6] px-4 py-3">
          <p className="text-xs text-[#77747b]">Write the content the merge should use. Edited blocks are saved as plain text.</p>
          {draft.map((row, index) => (
            <div className="flex items-start gap-2" key={index}>
              <select
                aria-label={`Block ${index + 1} type`}
                className="rounded-md border border-black/15 bg-white px-2 py-1.5 text-xs"
                onChange={(event) => updateRow(index, { type: event.target.value as DocumentBlockType })}
                value={row.type}
              >
                {blockTypes.map((type) => <option key={type.value} value={type.value}>{type.label}</option>)}
              </select>
              <textarea
                aria-label={`Block ${index + 1} text`}
                className="min-h-14 flex-1 resize-y rounded-md border border-black/15 bg-white px-2 py-1.5 text-sm outline-none focus:border-[#547462]"
                onChange={(event) => updateRow(index, { text: event.target.value })}
                value={row.text}
              />
              <button
                aria-label={`Remove block ${index + 1}`}
                className="rounded-md p-1.5 text-[#77747b] hover:bg-black/5 hover:text-red-700"
                onClick={() => setDraft(draft.filter((_, at) => at !== index))}
                type="button"
              >
                <Trash2 aria-hidden="true" size={14} />
              </button>
            </div>
          ))}
          <div className="flex flex-wrap items-center gap-2">
            <button
              className={button}
              onClick={() => setDraft([...draft, { type: 'PARAGRAPH', text: '', clauseNumber: null, depth: null, editor: null }])}
              type="button"
            >
              <Plus aria-hidden="true" size={13} />
              Add block
            </button>
            <span className="flex-1" />
            <button className="rounded-md px-3 py-1.5 text-xs font-semibold text-[#5d5a60] hover:bg-black/5" onClick={() => setDraft(null)} type="button">
              Cancel
            </button>
            <button
              className="rounded-md bg-[#26443c] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
              disabled={isBusy}
              onClick={() => void saveDraft()}
              type="button"
            >
              {isBusy ? 'Saving...' : 'Use this content'}
            </button>
          </div>
        </div>
      )}

      {canResolve && draft === null && (
        <footer className="flex flex-wrap items-center gap-2 border-t border-black/10 px-4 py-2.5">
          <button className={`${button} ${chosen('KEEP_THEIRS')}`} disabled={isBusy} onClick={() => void onResolve('KEEP_THEIRS')} type="button">
            Keep theirs
          </button>
          <button className={`${button} ${chosen('KEEP_MINE')}`} disabled={isBusy} onClick={() => void onResolve('KEEP_MINE')} type="button">
            Keep mine
          </button>
          <button className={`${button} ${chosen('MANUAL_EDIT')}`} disabled={isBusy} onClick={startEditing} type="button">
            <Pencil aria-hidden="true" size={12} />
            Edit manually
          </button>
        </footer>
      )}
    </article>
  )
}

export default ConflictCard
