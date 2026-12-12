import { WifiOff } from 'lucide-react'
import type { Collaborator } from '../../../services/collaborationService'
import type { CollaborationState } from '../document/useDocumentSession'
import { collaboratorColor } from './collaboratorColors'

const MAX_SHOWN = 5

function initials(name: string) {
  const words = name.split('@')[0].split(/[\s._-]+/).filter(Boolean)
  return words.slice(0, 2).map((word) => [...word][0].toUpperCase()).join('') || '?'
}

/** FR-1.2: Who else is editing this branch now. One entry per person, however many tabs they have open. */
function CollaboratorList({ collaboration, userId }: { collaboration: CollaborationState, userId: string }) {
  const { status, peers } = collaboration
  if (status === 'offline') {
    return (
      <span
        className="inline-flex items-center gap-1.5 text-xs font-semibold text-amber-800"
        role="status"
        title="You can keep editing. Your changes are shared when the connection returns."
      >
        <WifiOff aria-hidden="true" size={14} />
        Reconnecting...
      </span>
    )
  }

  const others = [...new Map(
    peers.filter((peer) => peer.userId !== userId).map((peer): [string, Collaborator] => [peer.userId, peer]),
  ).values()]
  if (others.length === 0) {
    return null
  }
  const names = others.map((peer) => peer.name)
  return (
    <ul aria-label="Also editing" className="flex items-center -space-x-1.5" title={`Also editing: ${names.join(', ')}`}>
      {others.slice(0, MAX_SHOWN).map((peer) => (
        <li
          className="flex size-8 items-center justify-center rounded-full border-2 border-[#f7f6f2] text-xs font-semibold text-white"
          key={peer.userId}
          style={{ backgroundColor: collaboratorColor(peer.color) }}
          title={`${peer.name} is editing`}
        >
          <span aria-hidden="true">{initials(peer.name)}</span>
          <span className="sr-only">{peer.name}</span>
        </li>
      ))}
      {others.length > MAX_SHOWN && (
        <li className="flex size-8 items-center justify-center rounded-full border-2 border-[#f7f6f2] bg-[#77747b] text-xs font-semibold text-white">
          +{others.length - MAX_SHOWN}
        </li>
      )}
    </ul>
  )
}

export default CollaboratorList
