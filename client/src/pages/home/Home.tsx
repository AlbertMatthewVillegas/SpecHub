import { useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router'
import authService from '../../services/authservice'
import documentService, { type DocumentSummary } from '../../services/documentService'

function Home() {
  const user = authService.getCurrentUser()
  const userId = user?.id
  const [documents, setDocuments] = useState<DocumentSummary[]>([])
  const [loadError, setLoadError] = useState('')
  const [isLoading, setIsLoading] = useState(true)

  useEffect(() => {
    if (!userId) {
      return
    }

    let isMounted = true
    documentService.getDocuments()
      .then((result) => {
        if (isMounted) {
          setDocuments(result)
        }
      })
      .catch((error: unknown) => {
        if (isMounted) {
          setLoadError(error instanceof Error ? error.message : 'Unable to load your documents.')
        }
      })
      .finally(() => {
        if (isMounted) {
          setIsLoading(false)
        }
      })

    return () => {
      isMounted = false
    }
  }, [userId])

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
          <Link
            className="inline-flex items-center gap-2 rounded-lg bg-[#26443c] px-5 py-3.5 text-sm font-semibold text-white transition hover:bg-[#1d3831]"
            to="/documents/new"
          >
            <span aria-hidden="true">＋</span>
            Create new document
          </Link>
        </div>

        <section aria-labelledby="documents-heading" className="mt-12">
          <div className="mb-5 flex items-center justify-between gap-4">
            <h2 className="font-display text-xl font-semibold" id="documents-heading">Your documents</h2>
            {!isLoading && <span className="text-xs text-[#8d8990]">{documents.length} {documents.length === 1 ? 'document' : 'documents'}</span>}
          </div>
          {loadError ? (
            <p className="rounded-xl border border-red-200 bg-red-50 p-5 text-sm text-red-800" role="alert">{loadError}</p>
          ) : isLoading ? (
            <p className="rounded-xl border border-black/10 bg-white p-8 text-sm text-[#77747b]">Loading your documents...</p>
          ) : documents.length > 0 ? (
            <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {documents.map((document) => (
                <li className="rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)]" key={document.id}>
                  <h3 className="font-display text-lg font-semibold">{document.title}</h3>
                  {document.description && <p className="mt-2 line-clamp-3 text-sm leading-6 text-[#77747b]">{document.description}</p>}
                  <p className="mt-5 text-xs text-[#8d8990]">
                    Created {new Date(document.createdAt).toLocaleDateString()}
                  </p>
                </li>
              ))}
            </ul>
          ) : (
            <div className="rounded-2xl border border-black/10 bg-white p-8 text-center shadow-[0_20px_60px_rgba(66,55,96,0.06)] sm:py-16">
              <span aria-hidden="true" className="mx-auto grid size-12 place-items-center rounded-2xl bg-[#e9e3fa] text-xl text-[#51466f]">✳</span>
              <p className="mt-5 font-display text-xl font-semibold">Your documents will live here</p>
              <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-[#77747b]">
                Start with a new document and make this space your own.
              </p>
              <Link className="mt-6 inline-flex text-sm font-semibold text-[#34594c] hover:underline" to="/documents/new">
                Create your first document <span className="ml-1" aria-hidden="true">↗</span>
              </Link>
            </div>
          )}
        </section>
      </section>
    </main>
  )
}

export default Home
