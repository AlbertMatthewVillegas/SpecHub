import { useState, type FormEvent, type ReactNode } from 'react'

type TextDialogProps = {
  title: string
  description: ReactNode
  label: string
  placeholder?: string
  initialValue?: string
  maxLength: number
  /** Whether the text may be left empty. */
  optional?: boolean
  submitLabel: string
  busyLabel: string
  isBusy: boolean
  error?: string
  danger?: boolean
  onCancel: () => void
  onSubmit: (text: string) => void
}

/** A dialog asking for one piece of text: a merge description or a reason for closing. */
function TextDialog({
  title,
  description,
  label,
  placeholder,
  initialValue = '',
  maxLength,
  optional = false,
  submitLabel,
  busyLabel,
  isBusy,
  error,
  danger = false,
  onCancel,
  onSubmit,
}: TextDialogProps) {
  const [text, setText] = useState(initialValue.slice(0, maxLength))
  const canSubmit = !isBusy && (optional || text.trim() !== '')

  function handleSubmit(event: FormEvent) {
    event.preventDefault()
    if (canSubmit) {
      onSubmit(text.trim())
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/30 p-4" role="presentation">
      <form
        aria-labelledby="text-dialog-title"
        aria-modal="true"
        className="w-full max-w-md rounded-xl bg-white p-5 shadow-xl"
        onKeyDown={(event) => event.key === 'Escape' && onCancel()}
        onSubmit={handleSubmit}
        role="dialog"
      >
        <h2 className="font-display text-lg font-semibold" id="text-dialog-title">{title}</h2>
        <div className="mt-1 text-sm text-[#77747b]">{description}</div>
        <label className="mt-4 block text-xs font-semibold text-[#3d3b40]">
          {label}{optional && <span className="font-normal text-[#9a979d]"> (optional)</span>}
          <textarea
            autoFocus
            className="mt-1 min-h-24 w-full resize-y rounded-md border border-black/15 px-3 py-2 text-sm font-normal outline-none focus:border-[#547462]"
            maxLength={maxLength}
            onChange={(event) => setText(event.target.value)}
            placeholder={placeholder}
            value={text}
          />
        </label>
        {error && <p className="mt-2 rounded-md bg-red-50 px-3 py-2 text-sm text-red-800" role="alert">{error}</p>}
        <div className="mt-4 flex justify-end gap-2">
          <button className="rounded-lg px-4 py-2 text-sm font-semibold text-[#5d5a60] hover:bg-black/5" onClick={onCancel} type="button">
            Cancel
          </button>
          <button
            className={`rounded-lg px-4 py-2 text-sm font-semibold text-white disabled:opacity-60 ${danger ? 'bg-red-700 hover:bg-red-800' : 'bg-[#26443c] hover:bg-[#1d3831]'}`}
            disabled={!canSubmit}
            type="submit"
          >
            {isBusy ? busyLabel : submitLabel}
          </button>
        </div>
      </form>
    </div>
  )
}

export default TextDialog
