import { useEffect, useState, type FormEvent } from 'react'
import changeRequestService, {
  CHANGE_REQUEST_DESCRIPTION_MAX,
  CHANGE_REQUEST_TITLE_MAX,
  type ChangeRequest,
} from '../../services/changeRequestService'
import versionControlService, { type BranchSummary } from '../../services/versionControlService'

type ProposeChangesDialogProps = {
  documentId: string
  branchId: string
  branchName: string
  hasUnsavedChanges: boolean
  onCancel: () => void
  onCreated: (changeRequest: ChangeRequest) => void
}

type Branches = { error: string, branches: BranchSummary[] }

/** FR-4.1: Proposes the open branch's saved changes for merging into another branch. */
function ProposeChangesDialog({ documentId, branchId, branchName, hasUnsavedChanges, onCancel, onCreated }: ProposeChangesDialogProps) {
  const [loaded, setLoaded] = useState<Branches | null>(null)
  const [targetId, setTargetId] = useState('')
  const [title, setTitle] = useState(branchName.slice(0, CHANGE_REQUEST_TITLE_MAX))
  const [description, setDescription] = useState('')
  const [isBusy, setIsBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    versionControlService.listBranches(documentId)
      .then((branches) => !cancelled && setLoaded({ error: '', branches: branches.filter((branch) => branch.id !== branchId) }))
      .catch((loadError: unknown) => !cancelled && setLoaded({
        error: loadError instanceof Error ? loadError.message : 'Unable to load branches.',
        branches: [],
      }))
    return () => {
      cancelled = true
    }
  }, [branchId, documentId])

  const targets = loaded?.branches ?? []
  // Until the user picks one, propose into the default branch.
  const target = targets.find((branch) => branch.id === targetId) ?? targets.find((branch) => branch.isDefault) ?? targets[0]

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (!target || !title.trim()) {
      return
    }
    setIsBusy(true)
    setError('')
    try {
      onCreated(await changeRequestService.createChangeRequest({
        sourceBranchId: branchId,
        targetBranchId: target.id,
        title,
        description,
      }))
    } catch (createError: unknown) {
      setError(createError instanceof Error ? createError.message : 'Unable to propose these changes.')
      setIsBusy(false)
    }
  }

  const field = 'mt-1 w-full rounded-md border border-black/15 px-3 py-2 text-sm font-normal outline-none focus:border-[#547462]'

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/30 p-4" role="presentation">
      <form
        aria-labelledby="propose-title"
        aria-modal="true"
        className="w-full max-w-lg rounded-xl bg-white p-5 shadow-xl"
        onKeyDown={(event) => event.key === 'Escape' && onCancel()}
        onSubmit={(event) => void handleSubmit(event)}
        role="dialog"
      >
        <h2 className="font-display text-lg font-semibold" id="propose-title">Propose changes</h2>
        <p className="mt-1 text-sm text-[#77747b]">
          Ask for the saved changes on <span className="font-mono">{branchName}</span> to be reviewed and merged into another
          branch. Versions you save on this branch later are added to the request.
        </p>
        {hasUnsavedChanges && (
          <p className="mt-3 rounded-md bg-amber-50 px-3 py-2 text-xs text-amber-900">
            You have unsaved changes. Only saved versions are proposed: save a version first to include them.
          </p>
        )}
        <label className="mt-4 block text-xs font-semibold text-[#3d3b40]">
          Merge into
          <select
            className={field}
            disabled={!loaded || targets.length === 0}
            onChange={(event) => setTargetId(event.target.value)}
            value={target?.id ?? ''}
          >
            {!loaded && <option value="">Loading branches...</option>}
            {loaded && targets.length === 0 && <option value="">No other branches</option>}
            {targets.map((branch) => (
              <option key={branch.id} value={branch.id}>{branch.name}{branch.isDefault ? ' (default)' : ''}</option>
            ))}
          </select>
        </label>
        <label className="mt-3 block text-xs font-semibold text-[#3d3b40]">
          Title
          <input
            autoFocus
            className={field}
            maxLength={CHANGE_REQUEST_TITLE_MAX}
            onChange={(event) => setTitle(event.target.value)}
            placeholder="For example: Update delivery terms after supplier review"
            value={title}
          />
        </label>
        <label className="mt-3 block text-xs font-semibold text-[#3d3b40]">
          Description <span className="font-normal text-[#9a979d]">(optional)</span>
          <textarea
            className={`${field} min-h-24 resize-y`}
            maxLength={CHANGE_REQUEST_DESCRIPTION_MAX}
            onChange={(event) => setDescription(event.target.value)}
            placeholder="What changes and why, so reviewers know what to look for"
            value={description}
          />
        </label>
        {(error || loaded?.error) && (
          <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{error || loaded?.error}</p>
        )}
        <div className="mt-4 flex justify-end gap-2">
          <button className="rounded-lg px-4 py-2 text-sm font-semibold text-[#5d5a60] hover:bg-black/5" onClick={onCancel} type="button">
            Cancel
          </button>
          <button
            className="rounded-lg bg-[#26443c] px-4 py-2 text-sm font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
            disabled={isBusy || !target || !title.trim()}
            type="submit"
          >
            {isBusy ? 'Proposing...' : 'Propose changes'}
          </button>
        </div>
      </form>
    </div>
  )
}

export default ProposeChangesDialog
