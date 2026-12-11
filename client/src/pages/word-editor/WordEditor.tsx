import { useRef } from 'react'
import { Link, Navigate, useLocation, useParams } from 'react-router'
import { ChevronLeft, RefreshCw, ShieldCheck } from 'lucide-react'
import type { LexicalEditor } from 'lexical'
import authService from '../../services/authservice'
import CompliancePanel from './compliance/CompliancePanel'
import useDraftComplianceCheck from './compliance/useDraftComplianceCheck'
import DocxEditor from './editor/DocxEditor'

type WordEditorLocationState = {
  title?: string
}

type WordEditorWorkspaceProps = {
  documentId: string
  title: string | undefined
}

function WordEditorWorkspace({ documentId, title }: WordEditorWorkspaceProps) {
  const editorRef = useRef<LexicalEditor | null>(null)
  const compliance = useDraftComplianceCheck(documentId, editorRef)
  const { isChecking, isOpen } = compliance.state

  return (
    <main className="flex h-screen flex-col overflow-hidden bg-[#f7f6f2] text-[#242328]">
      <header className="flex h-[72px] shrink-0 items-center justify-between gap-4 border-b border-black/10 px-5">
        <div className="flex min-w-0 items-center gap-4">
          <Link
            className="flex items-center gap-1 text-sm font-semibold text-[#547462] hover:text-[#26443c]"
            to="/home"
          >
            <ChevronLeft aria-hidden="true" size={16} />
            Back
          </Link>
          <h1 className="truncate font-display text-lg font-semibold">{title || 'Untitled document'}</h1>
        </div>
        <button
          className="inline-flex items-center gap-1.5 rounded-lg bg-[#26443c] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#1d3831] disabled:cursor-wait disabled:opacity-70"
          disabled={isChecking}
          onClick={() => void compliance.runCheck()}
          type="button"
        >
          {isChecking
            ? <RefreshCw aria-hidden="true" className="animate-spin" size={16} />
            : <ShieldCheck aria-hidden="true" size={16} />}
          {isChecking ? 'Checking...' : 'Check compliance'}
        </button>
      </header>

      <div className="flex min-h-0 flex-1">
        <section className="min-w-0 flex-1" aria-label="Document editor">
          <DocxEditor
            documentId={documentId}
            documentTitle={title || 'document'}
            editorRef={editorRef}
            onChange={compliance.markDocumentChanged}
          />
        </section>
        {isOpen && (
          <CompliancePanel
            documentId={documentId}
            onClose={compliance.close}
            onRecheck={() => void compliance.runCheck()}
            onReveal={compliance.revealResult}
            state={compliance.state}
          />
        )}
      </div>
    </main>
  )
}

function WordEditor() {
  const user = authService.getCurrentUser()
  const { documentId } = useParams()
  const location = useLocation()
  const title = (location.state as WordEditorLocationState | null)?.title

  if (!user) {
    return <Navigate to="/login" replace />
  }
  if (!documentId) {
    return <Navigate to="/home" replace />
  }

  return <WordEditorWorkspace documentId={documentId} key={documentId} title={title} />
}

export default WordEditor
