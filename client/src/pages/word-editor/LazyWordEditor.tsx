import { Suspense, lazy } from 'react'

const WordEditor = lazy(() => import('./WordEditor'))

/** Loads the word editor (and its Lexical bundle) only when a document is opened. */
function LazyWordEditor() {
  return (
    <Suspense fallback={<p className="p-6 text-sm text-[#77747b]">Loading editor...</p>}>
      <WordEditor />
    </Suspense>
  )
}

export default LazyWordEditor
