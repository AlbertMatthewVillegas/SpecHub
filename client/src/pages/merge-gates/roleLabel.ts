import type { Role } from '../../entities/common'

/** "QUALITY_MANAGER" as "Quality manager". */
function roleLabel(role: Role) {
  const words = role.toLowerCase().replaceAll('_', ' ')
  return words.charAt(0).toUpperCase() + words.slice(1)
}

export default roleLabel
