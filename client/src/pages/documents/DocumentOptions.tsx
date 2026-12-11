import { Link, Navigate, useParams } from 'react-router'
import authService from '../../services/authservice'
import GroupManagement from './GroupManagement'

function DocumentOptions() {
  const user = authService.getCurrentUser()
  const { documentId } = useParams()

  if (!user) {
    return <Navigate to="/login" replace />
  }
  if (!documentId) {
    return <Navigate to="/home" replace />
  }

  return (
    <main className="min-h-screen bg-[#f7f6f2] text-[#242328]">
      <header className="mx-auto flex h-[82px] w-[calc(100%-40px)] max-w-6xl items-center justify-between border-b border-black/10 sm:h-[94px]">
        <Link className="flex items-center gap-2.5 font-display text-xl font-bold tracking-tight" to="/home">
          <span className="grid size-8 place-items-center rounded-xl rounded-br-sm bg-[#c9ef9a] text-xl text-[#28443c]">s</span>
          spechub
        </Link>
        <Link className="text-sm font-semibold text-[#547462] hover:text-[#26443c]" to="/home">
          Back to your space
        </Link>
      </header>

      <section className="mx-auto w-[calc(100%-40px)] max-w-3xl py-14 sm:py-20">
        <span className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">DOCUMENT OPTIONS</span>
        <h1 className="mt-3 font-display text-3xl font-semibold tracking-tight sm:text-4xl">Document settings</h1>
        <p className="mt-3 break-all text-sm leading-7 text-[#77747b]">Document ID: {documentId}</p>
        <GroupManagement documentId={documentId} key={documentId} />
      </section>
    </main>
  )
}

export default DocumentOptions
