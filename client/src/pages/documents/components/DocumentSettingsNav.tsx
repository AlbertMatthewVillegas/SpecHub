import { FileCheck, GitPullRequestArrow, ScrollText, Sparkles, Users } from 'lucide-react'
import { Link } from 'react-router'
import type { DocumentSettingsSection } from '../documentSettingsSections'

const links = {
  access: { label: 'Access', Icon: Users },
  'merge-gates': { label: 'Merge gates', Icon: GitPullRequestArrow },
  ai: { label: 'AI features', Icon: Sparkles },
  audit: { label: 'Audit log', Icon: ScrollText },
  reports: { label: 'Reports', Icon: FileCheck },
}

type DocumentSettingsNavProps = {
  current: DocumentSettingsSection
  sections: DocumentSettingsSection[]
}

/** The document settings sidebar; on small screens the sections are side by side above the content. */
function DocumentSettingsNav({ current, sections }: DocumentSettingsNavProps) {
  return (
    <nav aria-label="Document settings" className="flex gap-1 overflow-x-auto md:sticky md:top-8 md:flex-col">
      {sections.map((id) => {
        const { label, Icon } = links[id]
        return (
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
        )
      })}
    </nav>
  )
}

export default DocumentSettingsNav
