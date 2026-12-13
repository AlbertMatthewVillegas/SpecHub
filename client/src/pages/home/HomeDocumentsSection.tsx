import { Link } from 'react-router'
import type { DocumentSummary } from '../../services/documentService'
import DocumentList from './DocumentList'

type HomeDocumentsSectionProps = {
  documents: DocumentSummary[]
  /** On all pages. */
  totalDocuments: number
  userId: string
  loadError: string
  isLoading: boolean
  onDeleted: (document: DocumentSummary) => void
}

type DocumentCountProps = {
  count: number
  isLoading: boolean
}

function DocumentCount({ count, isLoading }: DocumentCountProps) {
  if (isLoading) {
    return null
  }

  let label = 'documents'
  if (count === 1) {
    label = 'document'
  }

  return <span className="text-xs text-[#8d8990]">{count} {label}</span>
}

function DocumentContent({ documents, userId, loadError, isLoading, onDeleted }: HomeDocumentsSectionProps) {
  if (loadError) {
    return <p className="rounded-xl border border-red-200 bg-red-50 p-5 text-sm text-red-800" role="alert">{loadError}</p>
  }
  if (isLoading) {
    return <p className="rounded-xl border border-black/10 bg-white p-8 text-sm text-[#77747b]">Loading your documents...</p>
  }
  if (documents.length > 0) {
    return <DocumentList documents={documents} onDeleted={onDeleted} userId={userId} />
  }

  return (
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
  )
}

function HomeDocumentsSection(props: HomeDocumentsSectionProps) {
  return (
    <section aria-labelledby="documents-heading" className="mt-12">
      <div className="mb-5 flex items-center justify-between gap-4">
        <h2 className="font-display text-xl font-semibold" id="documents-heading">Your documents</h2>
        <DocumentCount count={props.totalDocuments} isLoading={props.isLoading} />
      </div>
      <DocumentContent {...props} />
    </section>
  )
}

export default HomeDocumentsSection
