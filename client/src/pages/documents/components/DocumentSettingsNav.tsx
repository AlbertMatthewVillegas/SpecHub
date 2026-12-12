import { GitPullRequestArrow, Users } from 'lucide-react'
import { Link } from 'react-router'

export type DocumentSettingsSection = 'access' | 'merge-gates'

const sections = [
  { id: 'access', label: 'Access groups', Icon: Users },
  { id: 'merge-gates', label: 'Merge gates', Icon: GitPullRequestArrow },
] as const

/** The document settings sidebar; on small screens the sections are side by side above the content. */
function DocumentSettingsNav({ current }: { current: DocumentSettingsSection }) {
  return (
    <nav aria-label="Document settings" className="flex gap-1 overflow-x-auto md:sticky md:top-8 md:flex-col">
      {sections.map(({ id, label, Icon }) => (
        <Link
          aria-current={id === current ? 'page' : undefined}
          className={`inline-flex shrink-0 items-center gap-2.5 rounded-lg px-3 py-2.5 text-sm font-semibold transition ${id === current ? 'bg-[#e4ecdf] text-[#26443c]' : 'text-[#5d5a60] hover:bg-black/5'}`}
          key={id}
          replace
          to={`?section=${id}`}
        >
          <Icon aria-hidden="true" size={16} />
          {label}
        </Link>
      ))}
    </nav>
  )
}

export default DocumentSettingsNav
