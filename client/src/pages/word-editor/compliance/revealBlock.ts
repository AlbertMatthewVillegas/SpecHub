import type { RefObject } from 'react'
import type { LexicalEditor } from 'lexical'
import { $selectComplianceRange, type ExtractedComplianceBlock } from './complianceBlocks'

const FLASH_CLASS = 'docx-compliance-flash'
const FLASH_MS = 1600

/** Selects a checked block's text, scrolls to it and highlights it for a moment. */
function revealBlock(
  editor: LexicalEditor,
  extracted: ExtractedComplianceBlock,
  start: number | null,
  end: number | null,
  flashTimeoutRef: RefObject<number | undefined>,
) {
  editor.update(() => {
    $selectComplianceRange(extracted, start, end)
  }, {
    onUpdate: () => {
      const element = editor.getElementByKey(extracted.nodeKey)
      if (!element) {
        return
      }
      element.scrollIntoView({ behavior: 'smooth', block: 'center' })
      element.classList.remove(FLASH_CLASS)
      // Restart the animation when the same block is revealed twice in a row.
      void element.offsetWidth
      element.classList.add(FLASH_CLASS)
      window.clearTimeout(flashTimeoutRef.current)
      flashTimeoutRef.current = window.setTimeout(() => element.classList.remove(FLASH_CLASS), FLASH_MS)
    },
  })
  editor.focus()
}

export default revealBlock
