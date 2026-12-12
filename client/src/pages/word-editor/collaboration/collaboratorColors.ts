/** Dark enough for white text on them (WCAG AA) and distinct from each other. */
const COLORS = ['#1d6fb8', '#b4341f', '#6a3fb5', '#0b7a5c', '#a8327a', '#8a5a00', '#3f4fc4', '#5b6a1c']

export function collaboratorColor(index: number): string {
  return COLORS[index % COLORS.length]
}
