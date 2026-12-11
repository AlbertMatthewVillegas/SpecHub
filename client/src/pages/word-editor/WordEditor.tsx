import { Link, Navigate, useLocation, useParams } from 'react-router'
import { ChevronLeft, ShieldCheck } from 'lucide-react'
import authService from '../../services/authservice'
import DocxEditor from './editor/DocxEditor'

type WordEditorLocationState = {
  title?: string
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
          className="inline-flex items-center gap-1.5 rounded-lg bg-[#26443c] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#1d3831]"
          type="button"
        >
          <ShieldCheck aria-hidden="true" size={16} />
          Check compliance
        </button>
      </header>

      <section className="min-h-0 flex-1" aria-label="Document editor">
        <DocxEditor documentId={documentId} documentTitle={title || 'document'} />
      </section>
    </main>
  )
}

export default WordEditor
