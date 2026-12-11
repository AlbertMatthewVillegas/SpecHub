import mammoth from 'mammoth'
import { $generateNodesFromDOM } from '@lexical/html'
import { $getRoot, $insertNodes, type LexicalEditor } from 'lexical'

/** Maps common Word styles that mammoth does not map by default onto elements the editor understands. */
const styleMap = [
  "p[style-name='Title'] => h1:fresh",
  "p[style-name='Subtitle'] => h2:fresh",
  "p[style-name='Quote'] => blockquote:fresh",
  "p[style-name='Intense Quote'] => blockquote:fresh",
  "r[style-name='Strong'] => strong",
  "r[style-name='Emphasis'] => em",
  'u => u',
  'strike => s',
]

export type DocxImportResult = {
  warnings: string[]
}

/** Replaces the editor's content with the content of a .docx file. */
export async function importDocx(editor: LexicalEditor, file: File): Promise<DocxImportResult> {
  const arrayBuffer = await file.arrayBuffer()
  const result = await mammoth.convertToHtml({ arrayBuffer }, { styleMap })
  const dom = new DOMParser().parseFromString(result.value, 'text/html')

  await new Promise<void>((resolve) => {
    editor.update(() => {
      const nodes = $generateNodesFromDOM(editor, dom)
      const root = $getRoot()
      root.clear()
      root.select()
      $insertNodes(nodes)
    }, { onUpdate: resolve })
  })

  return {
    warnings: result.messages
      .filter((message) => message.type === 'warning' || message.type === 'error')
      .map((message) => message.message),
  }
}
