import { Link, Navigate, useNavigate } from 'react-router'
import { FormSuccess } from '../components/FormConditionalContent'
import Pagination from '../components/Pagination'
import useNotice from '../components/useNotice'
import authService from '../../services/authservice'
import type { DocumentSummary } from '../../services/documentService'
import HomeDocumentsSection from './HomeDocumentsSection'
import useHome from './useHome'

function Home() {
  const user = authService.getCurrentUser()
  const notice = useNotice()
  const navigate = useNavigate()
  const {
    documents, totalDocuments, totalPages, page, showPage, reloadAfterDelete, loadError, isLoading,
  } = useHome(user?.id)

  function handleDeleted(document: DocumentSummary) {
    reloadAfterDelete()
    navigate('/home', { replace: true, state: { notice: `“${document.title}” was deleted.` } })
  }

  if (!user) {
    return <Navigate to="/login" replace />
  }

  return (
    <main className="min-h-screen bg-[#f7f6f2] text-[#242328]">
      <header className="mx-auto flex h-[82px] w-[calc(100%-40px)] max-w-6xl items-center justify-between border-b border-black/10 sm:h-[94px]">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold tracking-tight" to="/home">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span>
          spechub
        </Link>
        <Link className="text-sm font-semibold text-[#547462] hover:text-[#26443c]" to="/dashboard">
          {user.name?.trim() || 'Your account'}
        </Link>
      </header>

      <section className="mx-auto w-[calc(100%-40px)] max-w-6xl py-14 sm:py-20">
        <span className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">YOUR SPACE</span>
        <div className="mt-4 flex flex-wrap items-end justify-between gap-6">
          <div>
            <h1 className="font-display text-4xl font-semibold tracking-tight sm:text-5xl">
              Welcome, {user.name?.trim() || 'Spechub member'}.
            </h1>
            <p className="mt-3 max-w-xl text-sm leading-7 text-[#77747b]">
              A home for the documents you’re ready to bring to life.
            </p>
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <Link
              className="inline-flex items-center gap-2 rounded-lg bg-[#26443c] px-5 py-3.5 text-sm font-semibold text-white transition hover:bg-[#1d3831]"
              to="/documents/new"
            >
              <span aria-hidden="true">＋</span>
              Create new document
            </Link>
          </div>
        </div>

        <FormSuccess
          className="mt-8 rounded-xl border border-[#cfe0c4] bg-[#f3f7ef] p-4 text-sm text-[#34594c]"
          message={notice}
        />
        <HomeDocumentsSection
          documents={documents}
          isLoading={isLoading}
          loadError={loadError}
          onDeleted={handleDeleted}
          totalDocuments={totalDocuments}
          userId={user.id}
        />
        <Pagination isLoading={isLoading} label="Document pages" onChange={showPage} page={page} totalPages={totalPages} />
      </section>
    </main>
  )
}

export default Home
