import { useRef, useState, type ChangeEvent } from 'react'
import { useLexicalComposerContext } from '@lexical/react/LexicalComposerContext'
import { $getRoot } from 'lexical'
import { Download, Loader2, Upload } from 'lucide-react'

const DOCX_MIME = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
const MAX_IMPORT_BYTES = 20 * 1024 * 1024

type DocxFileActionsProps = {
  fileName: string
}

function safeFileName(name: string) {
  const cleaned = name.replace(/[\\/:*?"<>|]+/g, ' ').replace(/\s+/g, ' ').trim()
  return `${cleaned || 'document'}.docx`
}

function DocxFileActions({ fileName }: DocxFileActionsProps) {
  const [editor] = useLexicalComposerContext()
  const inputRef = useRef<HTMLInputElement>(null)
  const [pending, setPending] = useState<'import' | 'export' | null>(null)
  const [message, setMessage] = useState<{ tone: 'error' | 'info'; text: string } | null>(null)

  async function handleImport(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) {
      return
    }
    if (!file.name.toLowerCase().endsWith('.docx')) {
      setMessage({ tone: 'error', text: 'Choose a Word document (.docx).' })
      return
    }
    if (file.size > MAX_IMPORT_BYTES) {
      setMessage({ tone: 'error', text: 'That file is larger than 20 MB.' })
      return
    }
    const hasContent = editor.getEditorState().read(() => $getRoot().getTextContent().trim().length > 0)
    if (hasContent && !window.confirm('Importing replaces the current content of this document. Continue?')) {
      return
    }

    setPending('import')
    setMessage(null)
    try {
      const { importDocx } = await import('./importDocx')
      const { warnings } = await importDocx(editor, file)
      setMessage(warnings.length > 0
        ? { tone: 'info', text: `Imported ${file.name}. Some formatting could not be converted.` }
        : { tone: 'info', text: `Imported ${file.name}.` })
    } catch {
      setMessage({ tone: 'error', text: 'This file could not be read as a Word document.' })
    } finally {
      setPending(null)
    }
  }

  async function handleExport() {
    setPending('export')
    setMessage(null)
    try {
      const { exportDocx } = await import('./exportDocx')
      const blob = await exportDocx(editor.getEditorState())
      const url = URL.createObjectURL(new Blob([blob], { type: DOCX_MIME }))
      const link = document.createElement('a')
      link.href = url
      link.download = safeFileName(fileName)
      document.body.append(link)
      link.click()
      link.remove()
      setTimeout(() => URL.revokeObjectURL(url), 0)
    } catch {
      setMessage({ tone: 'error', text: 'The document could not be exported.' })
    } finally {
      setPending(null)
    }
  }

  const buttonClassName = 'inline-flex h-8 shrink-0 items-center gap-1.5 rounded-md border border-black/10 px-2.5 text-xs font-semibold text-[#3d3b40] transition hover:bg-[#eef3ea] disabled:cursor-not-allowed disabled:opacity-50'

  return (
    <div className="ml-auto flex flex-wrap items-center justify-end gap-1.5 pl-2">
      {message && (
        <span
          className={`max-w-56 truncate text-xs ${message.tone === 'error' ? 'text-red-700' : 'text-[#547462]'}`}
          role={message.tone === 'error' ? 'alert' : 'status'}
          title={message.text}
        >
          {message.text}
        </span>
      )}
      <input
        accept={`.docx,${DOCX_MIME}`}
        className="hidden"
        onChange={(event) => void handleImport(event)}
        ref={inputRef}
        type="file"
      />
      <button
        className={buttonClassName}
        disabled={pending !== null}
        onClick={() => inputRef.current?.click()}
        type="button"
      >
        {pending === 'import'
          ? <Loader2 aria-hidden="true" className="animate-spin" size={14} />
          : <Upload aria-hidden="true" size={14} />}
        Import .docx
      </button>
      <button
        className={buttonClassName}
        disabled={pending !== null}
        onClick={() => void handleExport()}
        type="button"
      >
        {pending === 'export'
          ? <Loader2 aria-hidden="true" className="animate-spin" size={14} />
          : <Download aria-hidden="true" size={14} />}
        Export .docx
      </button>
    </div>
  )
}

export default DocxFileActions
