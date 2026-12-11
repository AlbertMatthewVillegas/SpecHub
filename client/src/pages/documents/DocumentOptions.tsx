import { Link, Navigate, useParams } from 'react-router'
import { ChevronLeft } from 'lucide-react'
import authService from '../../services/authservice'
import GroupManagement from './GroupManagement'
import useDocumentSettingsAccess from './useDocumentSettingsAccess'

function DocumentOptions() {
  const user = authService.getCurrentUser()
  const { documentId } = useParams()
  const access = useDocumentSettingsAccess(documentId ?? '', user?.id ?? '')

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
        <Link className="flex items-center gap-1 text-sm font-semibold text-[#547462] hover:text-[#26443c]" to="/home">
          <ChevronLeft aria-hidden="true" size={16} />
          Back to your space
        </Link>
      </header>

      <section className="mx-auto w-[calc(100%-40px)] max-w-3xl py-14 sm:py-20">
        <span className="text-[10px] font-bold tracking-[1.4px] text-[#737077] uppercase">DOCUMENT OPTIONS</span>
        <h1 className="mt-3 font-display text-3xl font-semibold tracking-tight sm:text-4xl">Document settings</h1>
        <p className="mt-3 break-all text-sm leading-7 text-[#77747b]">Document ID: {documentId}</p>
        {access.isLoading && (
          <p className="mt-10 rounded-2xl border border-black/10 bg-white p-6 text-sm text-[#77747b]">
            Loading document access...
          </p>
        )}
        {access.error && <p className="mt-10 text-sm text-red-700" role="alert">{access.error}</p>}
        {!access.isLoading && !access.error && (
          <>
            {!access.canManage && (
              <p className="mt-4 text-sm text-[#77747b]">
                You can view access groups. Only document administrators can make changes.
              </p>
            )}
            <GroupManagement
              canManage={access.canManage}
              documentId={documentId}
              documentUsers={access.documentUsers}
              key={documentId}
              onDocumentUserUpdated={access.updateDocumentUser}
            />
          </>
        )}
      </section>
    </main>
  )
}

export default DocumentOptions
