import type { Group } from '../../../entities/access'

function GroupSummary({ group }: { group: Group }) {
  return (
    <div className="min-w-0">
      <p className="truncate text-sm font-semibold">{group.name}</p>
      {group.description && <p className="mt-1 text-sm text-[#77747b]">{group.description}</p>}
    </div>
  )
}

export default GroupSummary
