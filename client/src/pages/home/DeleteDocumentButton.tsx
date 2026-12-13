import { useState } from 'react'
import { Trash2 } from 'lucide-react'
import documentService, { type DocumentSummary } from '../../services/documentService'

type DeleteDocumentButtonProps = {
  document: DocumentSummary
  onDeleted: (document: DocumentSummary) => void
}

/** Deletes a document after asking for confirmation. Shown only to its owner; the server checks this too. */
function DeleteDocumentButton({ document, onDeleted }: DeleteDocumentButtonProps) {
  const [isConfirming, setIsConfirming] = useState(false)
  const [isDeleting, setIsDeleting] = useState(false)
  const [error, setError] = useState('')
  const titleId = `delete-${document.id}-title`
  const descriptionId = `delete-${document.id}-description`

  function cancel() {
    if (!isDeleting) {
      setIsConfirming(false)
      setError('')
    }
  }

  async function confirm() {
    setIsDeleting(true)
    setError('')
    try {
      await documentService.deleteDocument(document.id)
    } catch (requestError: unknown) {
      setError(requestError instanceof Error ? requestError.message : 'Unable to delete the document.')
      setIsDeleting(false)
      return
    }
    onDeleted(document)
  }

  return (
    <>
      <button
        aria-label={`Delete ${document.title}`}
        className="inline-flex items-center rounded-lg border border-black/10 bg-white p-3 text-red-700 transition hover:bg-red-50"
        onClick={() => setIsConfirming(true)}
        title="Delete document"
        type="button"
      >
        <Trash2 aria-hidden="true" size={16} />
      </button>
      {isConfirming && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/30 p-4" role="presentation">
          <div
            aria-describedby={descriptionId}
            aria-labelledby={titleId}
            aria-modal="true"
            className="w-full max-w-md rounded-xl bg-white p-5 shadow-xl"
            onKeyDown={(event) => event.key === 'Escape' && cancel()}
            role="alertdialog"
          >
            <h2 className="font-display text-lg font-semibold" id={titleId}>Delete document?</h2>
            <p className="mt-1 text-sm leading-6 break-words text-[#77747b]" id={descriptionId}>
              “{document.title}” will be permanently deleted for everyone, with all its versions, branches, change
              requests and comments. This cannot be undone.
            </p>
            {error && <p className="mt-3 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{error}</p>}
            <div className="mt-4 flex justify-end gap-2">
              <button
                autoFocus
                className="rounded-lg px-4 py-2 text-sm font-semibold text-[#5d5a60] hover:bg-black/5 disabled:opacity-60"
                disabled={isDeleting}
                onClick={cancel}
                type="button"
              >
                Cancel
              </button>
              <button
                className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white hover:bg-red-800 disabled:opacity-60"
                disabled={isDeleting}
                onClick={() => void confirm()}
                type="button"
              >
                {isDeleting ? 'Deleting...' : 'Delete'}
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  )
}

export default DeleteDocumentButton
