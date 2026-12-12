import { Settings } from 'lucide-react'
import { Link } from 'react-router'

type DocumentOptionsButtonProps = {
  documentId: string
}

function DocumentOptionsButton({ documentId }: DocumentOptionsButtonProps) {
  return (
    <Link
      aria-label="Document settings"
      className="inline-flex items-center gap-2 rounded-lg border border-black/10 bg-white px-4 py-2.5 text-sm font-semibold text-[#48454b] transition hover:bg-[#f7f6f2]"
      to={`/document-options/${encodeURIComponent(documentId)}`}
    >
      <Settings aria-hidden="true" size={16} />
      Settings
    </Link>
  )
}

export default DocumentOptionsButton
