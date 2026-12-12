import { useEffect, useRef, useState, type ChangeEvent } from 'react'
import { ChevronDown, Download, ListOrdered, Loader2, Upload } from 'lucide-react'
import type { DocumentExportFormat } from '../../../services/documentService'
import type { DocumentSession } from '../document/useDocumentSession'

const DOCX_MIME = 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'

const exportOptions: { format: DocumentExportFormat, label: string }[] = [
  { format: 'DOCX', label: 'Word (.docx)' },
  { format: 'PDF', label: 'PDF (.pdf)' },
  { format: 'MARKDOWN', label: 'Markdown (.md)' },
]

const buttonClassName = 'inline-flex h-8 shrink-0 items-center gap-1.5 rounded-md border border-black/10 px-2.5 text-xs font-semibold text-[#3d3b40] transition hover:bg-[#eef3ea] disabled:cursor-not-allowed disabled:opacity-50'

/** Import (FR-1.5), export (FR-1.6) and clause renumbering (FR-1.1) for the editor toolbar. */
function DocumentFileActions({ session }: { session: DocumentSession }) {
  const inputRef = useRef<HTMLInputElement>(null)
  const menuRef = useRef<HTMLDivElement>(null)
  const [isMenuOpen, setIsMenuOpen] = useState(false)
  const { status, pendingFileAction, recovery } = session.state
  const isDisabled = status !== 'ready' || pendingFileAction !== null || recovery !== null
  /** Earlier versions are read-only: they can be exported but not changed. */
  const isEditDisabled = isDisabled || session.isViewingVersion

  useEffect(() => {
    if (!isMenuOpen) {
      return undefined
    }
    const onPointerDown = (event: PointerEvent) => {
      if (!menuRef.current?.contains(event.target as Node)) {
        setIsMenuOpen(false)
      }
    }
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setIsMenuOpen(false)
      }
    }
    document.addEventListener('pointerdown', onPointerDown)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('pointerdown', onPointerDown)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [isMenuOpen])

  function handleImport(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (file) {
      void session.importFile(file)
    }
  }

  return (
    <div className="ml-auto flex flex-wrap items-center justify-end gap-1.5 pl-2">
      <button
        className={buttonClassName}
        disabled={isEditDisabled}
        onClick={session.renumberClauses}
        title="Renumber typed clause numbers (1, 1.1, 2, ...) in sequence"
        type="button"
      >
        <ListOrdered aria-hidden="true" size={14} />
        Renumber clauses
      </button>
      <input
        accept={`.docx,${DOCX_MIME},.md,.markdown,text/markdown`}
        className="hidden"
        onChange={handleImport}
        ref={inputRef}
        type="file"
      />
      <button className={buttonClassName} disabled={isEditDisabled} onClick={() => inputRef.current?.click()} type="button">
        {pendingFileAction === 'import'
          ? <Loader2 aria-hidden="true" className="animate-spin" size={14} />
          : <Upload aria-hidden="true" size={14} />}
        Import
      </button>
      <div className="relative" ref={menuRef}>
        <button
          aria-expanded={isMenuOpen}
          aria-haspopup="menu"
          className={buttonClassName}
          disabled={isDisabled}
          onClick={() => setIsMenuOpen((open) => !open)}
          type="button"
        >
          {pendingFileAction === 'export'
            ? <Loader2 aria-hidden="true" className="animate-spin" size={14} />
            : <Download aria-hidden="true" size={14} />}
          Export
          <ChevronDown aria-hidden="true" size={12} />
        </button>
        {isMenuOpen && (
          <div className="absolute right-0 top-9 z-20 w-44 rounded-md border border-black/10 bg-white py-1 shadow-lg" role="menu">
            {exportOptions.map((option) => (
              <button
                className="block w-full px-3 py-1.5 text-left text-xs text-[#3d3b40] hover:bg-[#eef3ea]"
                key={option.format}
                onClick={() => {
                  setIsMenuOpen(false)
                  void session.exportAs(option.format)
                }}
                role="menuitem"
                type="button"
              >
                {option.label}
              </button>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}

export default DocumentFileActions
