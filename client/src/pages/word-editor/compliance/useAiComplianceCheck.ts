import { useCallback, useEffect, useRef, useState, type RefObject } from 'react'
import type { LexicalEditor } from 'lexical'
import aiService, { type AiComplianceReport, type AiFinding } from '../../../services/aiService'
import { $extractComplianceBlocks, type ExtractedComplianceBlock } from './complianceBlocks'
import revealBlock from './revealBlock'

type AiComplianceCheckState = {
  isChecking: boolean
  error: string
  report: AiComplianceReport | null
  blocks: ExtractedComplianceBlock[]
  /** The document has been edited since the report was produced. */
  isStale: boolean
}

const initialState: AiComplianceCheckState = { isChecking: false, error: '', report: null, blocks: [], isStale: false }

/** Asks the AI for possible compliance problems in the editor's content. Only runs when asked to. */
function useAiComplianceCheck(documentId: string, editorRef: RefObject<LexicalEditor | null>) {
  const [state, setState] = useState(initialState)
  const changedRef = useRef(false)
  const flashTimeoutRef = useRef<number | undefined>(undefined)

  useEffect(() => () => window.clearTimeout(flashTimeoutRef.current), [])

  const runCheck = useCallback(async (focus: string) => {
    const editor = editorRef.current
    if (!editor) {
      return
    }
    const blocks = editor.getEditorState().read(() => $extractComplianceBlocks())
    if (blocks.length === 0) {
      setState({ ...initialState, error: 'The document has no text to check.' })
      return
    }
    changedRef.current = false
    setState((current) => ({ ...current, isChecking: true, error: '' }))
    try {
      const report = await aiService.checkCompliance(documentId, blocks.map(({ block }) => block), focus)
      // The check takes a while, so the document may have been edited meanwhile.
      setState({ isChecking: false, error: '', report, blocks, isStale: changedRef.current })
    } catch (error: unknown) {
      setState((current) => ({
        ...current,
        isChecking: false,
        error: error instanceof Error ? error.message : 'Unable to run the AI check.',
      }))
    }
  }, [documentId, editorRef])

  const markDocumentChanged = useCallback(() => {
    changedRef.current = true
    setState((current) => (current.report && !current.isStale ? { ...current, isStale: true } : current))
  }, [])

  const reveal = useCallback((finding: AiFinding) => {
    const editor = editorRef.current
    const extracted = finding.blockIndex === null ? undefined : state.blocks[finding.blockIndex]
    if (editor && extracted) {
      revealBlock(editor, extracted, finding.locationStart, finding.locationEnd, flashTimeoutRef)
    }
  }, [editorRef, state.blocks])

  return { state, runCheck, markDocumentChanged, reveal }
}

export type AiComplianceCheckController = ReturnType<typeof useAiComplianceCheck>

export default useAiComplianceCheck
