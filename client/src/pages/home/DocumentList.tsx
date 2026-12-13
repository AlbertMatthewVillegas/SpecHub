import { Link } from 'react-router'
import type { DocumentSummary } from '../../services/documentService'
import DeleteDocumentButton from './DeleteDocumentButton'
import DocumentOptionsButton from './DocumentOptionsButton'
import DocumentDescription from './DocumentDescription'
import ComplianceManagementButton from '../compliance/ComplianceManagementButton'
import useComplianceManagementAccess from '../compliance/useComplianceManagementAccess'

type DocumentListProps = {
  documents: DocumentSummary[]
  userId: string
  onDeleted: (document: DocumentSummary) => void
}

function DocumentList({ documents, userId, onDeleted }: DocumentListProps) {
  const complianceAccess = useComplianceManagementAccess()
  const managedDocumentIds = new Set(complianceAccess.documents.map((document) => document.id))

  return (
    <>
      {complianceAccess.error && (
        <p className="mb-4 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800" role="alert">
          {complianceAccess.error}
        </p>
      )}
      <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {documents.map((document) => (
          <li className="rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)]" key={document.id}>
            <div className="flex items-start justify-between gap-3">
              <div className="min-w-0">
                <h3 className="font-display text-lg font-semibold">
                  <Link
                    className="hover:text-[#26443c] hover:underline"
                    state={{ title: document.title }}
                    to={`/documents/${encodeURIComponent(document.id)}/editor`}
                  >
                    {document.title}
                  </Link>
                </h3>
                {document.ownerId !== userId && (
                  <p className="mt-1 text-xs font-semibold text-[#547462]">Shared with you</p>
                )}
              </div>
              <div className="flex shrink-0 items-center gap-2">
                <DocumentOptionsButton documentId={document.id} />
                {document.ownerId === userId && <DeleteDocumentButton document={document} onDeleted={onDeleted} />}
              </div>
            </div>
            <DocumentDescription description={document.description} />
            <div className="mt-5 flex flex-wrap items-center justify-between gap-3">
              <p className="text-xs text-[#8d8990]">Created {new Date(document.createdAt).toLocaleDateString()}</p>
              <Link
                className="text-xs font-semibold text-[#547462] hover:underline"
                to={`/compliance/${encodeURIComponent(document.id)}/checks`}
              >
                Compliance results
              </Link>
            </div>
            {!complianceAccess.isLoading && managedDocumentIds.has(document.id) && (
              <div className="mt-3 border-t border-black/5 pt-3">
                <ComplianceManagementButton documentId={document.id} />
              </div>
            )}
          </li>
        ))}
      </ul>
    </>
  )
}

export default DocumentList
