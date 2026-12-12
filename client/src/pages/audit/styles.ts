export const cardClass = 'rounded-2xl border border-black/10 bg-white p-6 shadow-[0_20px_60px_rgba(66,55,96,0.06)] sm:p-8'
export const fieldClass = 'h-10 w-full min-w-0 rounded-lg border border-[#e8e6e8] bg-white px-3 text-sm font-normal'
export const primaryButtonClass = 'rounded-lg bg-[#26443c] px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-60'

/** "SET_APPROVED_VERSION" as "Set approved version". */
export function wordsOf(value: string) {
  const words = value.toLowerCase().replaceAll('_', ' ')
  return words.charAt(0).toUpperCase() + words.slice(1)
}
