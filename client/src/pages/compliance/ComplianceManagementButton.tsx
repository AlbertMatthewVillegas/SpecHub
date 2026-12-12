import { Link } from 'react-router'
import { ShieldCheck } from 'lucide-react'

type ComplianceManagementButtonProps = {
  documentId: string
}

function ComplianceManagementButton({ documentId }: ComplianceManagementButtonProps) {
  return (
    <Link
      className="inline-flex items-center gap-1.5 rounded-lg border border-[#26443c]/20 px-3 py-2 text-xs font-semibold text-[#26443c] transition hover:bg-[#f3f7ef]"
      to={`/compliance/${encodeURIComponent(documentId)}/rules`}
    >
      <ShieldCheck aria-hidden="true" size={15} />
      Manage compliance
    </Link>
  )
}

export default ComplianceManagementButton
