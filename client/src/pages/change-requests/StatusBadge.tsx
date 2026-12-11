import { GitMerge, GitPullRequest, GitPullRequestClosed, Undo2 } from 'lucide-react'
import type { ChangeRequestStatus } from '../../entities/common'

const styles: Record<ChangeRequestStatus, { label: string, className: string, Icon: typeof GitMerge }> = {
  OPEN: { label: 'Open', className: 'bg-[#eef3ea] text-[#26443c]', Icon: GitPullRequest },
  MERGED: { label: 'Merged', className: 'bg-violet-50 text-violet-800', Icon: GitMerge },
  REJECTED: { label: 'Rejected', className: 'bg-red-50 text-red-800', Icon: GitPullRequestClosed },
  WITHDRAWN: { label: 'Withdrawn', className: 'bg-black/5 text-[#5d5a60]', Icon: Undo2 },
}

function StatusBadge({ status }: { status: ChangeRequestStatus }) {
  const { label, className, Icon } = styles[status]
  return (
    <span className={`inline-flex shrink-0 items-center gap-1 rounded-full px-2 py-0.5 text-xs font-semibold ${className}`}>
      <Icon aria-hidden="true" size={12} />
      {label}
    </span>
  )
}

export default StatusBadge
