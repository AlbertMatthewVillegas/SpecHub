import type { DocumentSummary } from '../../services/documentService'
import DocumentOptionsButton from './DocumentOptionsButton'
import DocumentDescription from './DocumentDescription'

type DocumentListProps = {
  documents: DocumentSummary[]
  userId: string
}

function DocumentList({ documents, userId }: DocumentListProps) {
  return (
    <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
      {documents.map((document) => (
        <li className="rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)]" key={document.id}>
          <div className="flex items-start justify-between gap-3">
            <div className="min-w-0">
              <h3 className="font-display text-lg font-semibold">{document.title}</h3>
              {document.ownerId !== userId && (
                <p className="mt-1 text-xs font-semibold text-[#547462]">Shared with you</p>
              )}
            </div>
            <DocumentOptionsButton documentId={document.id} />
          </div>
          <DocumentDescription description={document.description} />
          <p className="mt-5 text-xs text-[#8d8990]">
            Created {new Date(document.createdAt).toLocaleDateString()}
          </p>
        </li>
      ))}
    </ul>
  )
}

export default DocumentList
