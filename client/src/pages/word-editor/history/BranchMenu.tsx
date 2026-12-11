import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Check, ChevronDown, GitBranch, Loader2, Pencil, Plus, Trash2 } from 'lucide-react'
import versionControlService, { type BranchSummary } from '../../../services/versionControlService'

const MAX_BRANCH_NAME_LENGTH = 100

type BranchMenuProps = {
  documentId: string
  /** The open branch, once the document has loaded. */
  branchId: string | null
  branchName: string | null
  /** The commit a new branch starts at: the version on screen. */
  startCommitId: string | null
  isViewingVersion: boolean
  /** The user may create, rename and delete branches (COMMIT); others can only switch. */
  canManage: boolean
  disabled: boolean
  hasUnsavedChanges: () => boolean
  onSwitch: (branch: BranchSummary) => void
  onCreated: (branch: BranchSummary, moveUnsavedChanges: boolean) => void
  onRenamed: (branch: BranchSummary) => void
  /** Called after a branch is deleted; the editor leaves it if it was open. */
  onDeleted: (branch: BranchSummary) => void
}

/** What a branch row is doing: showing, being renamed, or waiting for delete confirmation. */
type RowMode = { branchId: string, kind: 'rename' | 'delete' } | null

/** FR-2.2: Shows the open branch, switches to another, and creates a branch from the version on screen. */
function BranchMenu({
  documentId,
  branchId,
  branchName,
  startCommitId,
  isViewingVersion,
  canManage,
  disabled,
  hasUnsavedChanges,
  onSwitch,
  onCreated,
  onRenamed,
  onDeleted,
}: BranchMenuProps) {
  const menuRef = useRef<HTMLDivElement>(null)
  const [isOpen, setIsOpen] = useState(false)
  const [branches, setBranches] = useState<BranchSummary[] | null>(null)
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState('')
  const [isCreating, setIsCreating] = useState(false)
  const [name, setName] = useState('')
  const [moveChanges, setMoveChanges] = useState(true)
  const [isSubmitting, setIsSubmitting] = useState(false)
  const [isDirty, setIsDirty] = useState(false)
  const [rowMode, setRowMode] = useState<RowMode>(null)
  const [renameValue, setRenameValue] = useState('')
  const [busyBranchId, setBusyBranchId] = useState<string | null>(null)

  const close = useCallback(() => {
    setIsOpen(false)
    setIsCreating(false)
    setRowMode(null)
    setError('')
  }, [])

  function startRename(branch: BranchSummary) {
    setIsCreating(false)
    setError('')
    setRenameValue(branch.name)
    setRowMode({ branchId: branch.id, kind: 'rename' })
  }

  function startDelete(branch: BranchSummary) {
    setIsCreating(false)
    setError('')
    setRowMode({ branchId: branch.id, kind: 'delete' })
  }

  async function handleRename(event: FormEvent, branch: BranchSummary) {
    event.preventDefault()
    const trimmed = renameValue.trim()
    if (!trimmed || busyBranchId) {
      return
    }
    if (trimmed === branch.name) {
      setRowMode(null)
      return
    }
    setBusyBranchId(branch.id)
    setError('')
    try {
      const renamed = await versionControlService.renameBranch(branch.id, trimmed)
      setBranches((current) => current?.map((value) => (value.id === renamed.id ? renamed : value)) ?? null)
      setRowMode(null)
      onRenamed(renamed)
    } catch (renameError: unknown) {
      setError(renameError instanceof Error ? renameError.message : 'Unable to rename the branch.')
    } finally {
      setBusyBranchId(null)
    }
  }

  async function handleDelete(branch: BranchSummary) {
    if (busyBranchId) {
      return
    }
    setBusyBranchId(branch.id)
    setError('')
    try {
      await versionControlService.deleteBranch(branch.id)
      setBranches((current) => current?.filter((value) => value.id !== branch.id) ?? null)
      setRowMode(null)
      if (branch.id === branchId) {
        close()
      }
      onDeleted(branch)
    } catch (deleteError: unknown) {
      setError(deleteError instanceof Error ? deleteError.message : 'Unable to delete the branch.')
    } finally {
      setBusyBranchId(null)
    }
  }

  useEffect(() => {
    if (!isOpen) {
      return undefined
    }
    const onPointerDown = (event: PointerEvent) => {
      if (!menuRef.current?.contains(event.target as Node)) {
        close()
      }
    }
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        close()
      }
    }
    document.addEventListener('pointerdown', onPointerDown)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('pointerdown', onPointerDown)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [close, isOpen])

  async function open() {
    if (isOpen) {
      close()
      return
    }
    setIsOpen(true)
    setIsDirty(hasUnsavedChanges())
    setIsLoading(true)
    setError('')
    try {
      setBranches(await versionControlService.listBranches(documentId))
    } catch (loadError: unknown) {
      setError(loadError instanceof Error ? loadError.message : 'Unable to load branches.')
    } finally {
      setIsLoading(false)
    }
  }

  async function handleCreate(event: FormEvent) {
    event.preventDefault()
    const trimmed = name.trim()
    if (!trimmed || isSubmitting) {
      return
    }
    setIsSubmitting(true)
    setError('')
    try {
      const created = await versionControlService.createBranch(documentId, trimmed, startCommitId)
      setName('')
      close()
      onCreated(created, isDirty && moveChanges)
    } catch (createError: unknown) {
      setError(createError instanceof Error ? createError.message : 'Unable to create the branch.')
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div className="relative" ref={menuRef}>
      <button
        aria-expanded={isOpen}
        aria-haspopup="menu"
        aria-label={`Branch: ${branchName ?? 'loading'}`}
        className="inline-flex max-w-[220px] items-center gap-1.5 rounded-lg border border-black/10 bg-white px-3 py-2 text-sm font-semibold text-[#3d3b40] hover:bg-[#eef3ea] disabled:cursor-not-allowed disabled:opacity-50"
        disabled={disabled}
        onClick={() => void open()}
        title="Switch or create a branch"
        type="button"
      >
        <GitBranch aria-hidden="true" className="shrink-0" size={16} />
        <span className="truncate">{branchName ?? 'Branch'}</span>
        <ChevronDown aria-hidden="true" className="shrink-0" size={14} />
      </button>

      {isOpen && (
        <div className="absolute right-0 top-full z-40 mt-1 w-72 rounded-lg border border-black/10 bg-white py-1 shadow-lg">
          <p className="px-3 pb-1 pt-2 text-[11px] font-semibold uppercase tracking-wide text-[#77747b]">Branches</p>
          {isLoading && !branches && (
            <p className="flex items-center gap-2 px-3 py-2 text-sm text-[#77747b]">
              <Loader2 aria-hidden="true" className="animate-spin" size={14} />
              Loading branches...
            </p>
          )}
          <div className="max-h-64 overflow-y-auto" role="menu">
            {branches?.map((branch) => {
              const isCurrent = branch.id === branchId
              const isBusy = busyBranchId === branch.id
              if (rowMode?.branchId === branch.id && rowMode.kind === 'rename') {
                return (
                  <form className="flex items-center gap-1.5 px-3 py-1.5" key={branch.id} onSubmit={(event) => void handleRename(event, branch)}>
                    <input
                      aria-label={`New name for ${branch.name}`}
                      autoFocus
                      className="min-w-0 flex-1 rounded-md border border-black/15 px-2 py-1 text-sm outline-none focus:border-[#547462]"
                      maxLength={MAX_BRANCH_NAME_LENGTH}
                      onChange={(event) => setRenameValue(event.target.value)}
                      onKeyDown={(event) => {
                        if (event.key === 'Escape') {
                          event.stopPropagation()
                          setRowMode(null)
                        }
                      }}
                      value={renameValue}
                    />
                    <button
                      className="rounded-md bg-[#26443c] px-2.5 py-1 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
                      disabled={!renameValue.trim() || isBusy}
                      type="submit"
                    >
                      {isBusy ? 'Saving...' : 'Rename'}
                    </button>
                  </form>
                )
              }
              if (rowMode?.branchId === branch.id && rowMode.kind === 'delete') {
                return (
                  <div className="space-y-2 bg-red-50/60 px-3 py-2" key={branch.id} role="alertdialog" aria-label={`Delete ${branch.name}`}>
                    <p className="text-xs text-[#3d3b40]">
                      Delete <strong className="font-semibold">{branch.name}</strong>? Its versions stay in the document history.
                      {isCurrent && isDirty && ' Your unsaved changes on this branch will be lost.'}
                    </p>
                    <div className="flex justify-end gap-2">
                      <button
                        className="rounded-md px-2.5 py-1 text-xs font-semibold text-[#5d5a60] hover:bg-black/5"
                        onClick={() => setRowMode(null)}
                        type="button"
                      >
                        Cancel
                      </button>
                      <button
                        className="rounded-md bg-red-700 px-2.5 py-1 text-xs font-semibold text-white hover:bg-red-800 disabled:opacity-60"
                        disabled={isBusy}
                        onClick={() => void handleDelete(branch)}
                        type="button"
                      >
                        {isBusy ? 'Deleting...' : 'Delete branch'}
                      </button>
                    </div>
                  </div>
                )
              }
              return (
                <div className="group flex items-center hover:bg-[#eef3ea]" key={branch.id}>
                <button
                  aria-checked={isCurrent}
                  className="flex min-w-0 flex-1 items-center gap-2 py-2 pl-3 text-left text-sm"
                  onClick={() => {
                    close()
                    if (!isCurrent || isViewingVersion) {
                      onSwitch(branch)
                    }
                  }}
                  role="menuitemradio"
                  type="button"
                >
                  <span className="w-4 shrink-0">
                    {isCurrent && <Check aria-hidden="true" className="text-[#26443c]" size={14} />}
                  </span>
                  <span className="min-w-0 flex-1 truncate">{branch.name}</span>
                  {branch.isDefault && (
                    <span className="shrink-0 rounded-full bg-black/5 px-2 py-0.5 text-[11px] font-semibold text-[#5d5a60]">default</span>
                  )}
                </button>
                {canManage && (
                <div className="flex shrink-0 items-center pr-1.5 opacity-0 transition group-focus-within:opacity-100 group-hover:opacity-100">
                  <button
                    aria-label={`Rename ${branch.name}`}
                    className="rounded p-1.5 text-[#77747b] hover:bg-black/5 hover:text-[#242328]"
                    onClick={() => startRename(branch)}
                    title="Rename"
                    type="button"
                  >
                    <Pencil aria-hidden="true" size={13} />
                  </button>
                  {!branch.isDefault && (
                    <button
                      aria-label={`Delete ${branch.name}`}
                      className="rounded p-1.5 text-[#77747b] hover:bg-red-50 hover:text-red-700"
                      onClick={() => startDelete(branch)}
                      title="Delete"
                      type="button"
                    >
                      <Trash2 aria-hidden="true" size={13} />
                    </button>
                  )}
                </div>
                )}
                </div>
              )
            })}
          </div>

          {canManage && (
          <div className="mt-1 border-t border-black/10 pt-1">
            {isCreating
              ? (
                <form className="space-y-2 px-3 py-2" onSubmit={(event) => void handleCreate(event)}>
                  <label className="block text-xs font-semibold text-[#3d3b40]" htmlFor="new-branch-name">New branch name</label>
                  <input
                    autoFocus
                    className="w-full rounded-md border border-black/15 px-2.5 py-1.5 text-sm outline-none focus:border-[#547462]"
                    id="new-branch-name"
                    maxLength={MAX_BRANCH_NAME_LENGTH}
                    onChange={(event) => setName(event.target.value)}
                    placeholder="For example: supplier-review"
                    value={name}
                  />
                  <p className="text-xs text-[#77747b]">
                    Starts from {isViewingVersion ? 'the version on screen' : `the latest saved version of ${branchName ?? 'this branch'}`}.
                  </p>
                  {isDirty && (
                    <label className="flex items-start gap-2 text-xs text-[#3d3b40]">
                      <input
                        checked={moveChanges}
                        className="mt-0.5"
                        onChange={(event) => setMoveChanges(event.target.checked)}
                        type="checkbox"
                      />
                      Move my unsaved changes to the new branch
                    </label>
                  )}
                  <div className="flex justify-end gap-2 pt-1">
                    <button
                      className="rounded-md px-3 py-1.5 text-xs font-semibold text-[#5d5a60] hover:bg-black/5"
                      onClick={() => {
                        setIsCreating(false)
                        setError('')
                      }}
                      type="button"
                    >
                      Cancel
                    </button>
                    <button
                      className="rounded-md bg-[#26443c] px-3 py-1.5 text-xs font-semibold text-white hover:bg-[#1d3831] disabled:opacity-60"
                      disabled={!name.trim() || isSubmitting || !startCommitId}
                      type="submit"
                    >
                      {isSubmitting ? 'Creating...' : 'Create branch'}
                    </button>
                  </div>
                </form>
              )
              : (
                <button
                  className="flex w-full items-center gap-2 px-3 py-2 text-left text-sm font-semibold text-[#26443c] hover:bg-[#eef3ea]"
                  onClick={() => {
                    setRowMode(null)
                    setIsCreating(true)
                  }}
                  type="button"
                >
                  <Plus aria-hidden="true" size={14} />
                  New branch
                </button>
              )}
          </div>
          )}
          {error && <p className="mx-3 mb-2 mt-1 rounded-md bg-red-50 px-2.5 py-1.5 text-xs text-red-700" role="alert">{error}</p>}
        </div>
      )}
    </div>
  )
}

export default BranchMenu
