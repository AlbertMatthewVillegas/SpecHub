import { useState, type ReactNode, type RefObject } from 'react'
import { AutoFocusPlugin } from '@lexical/react/LexicalAutoFocusPlugin'
import { AutoLinkPlugin, createLinkMatcherWithRegExp } from '@lexical/react/LexicalAutoLinkPlugin'
import { CheckListPlugin } from '@lexical/react/LexicalCheckListPlugin'
import { ClickableLinkPlugin } from '@lexical/react/LexicalClickableLinkPlugin'
import { LexicalComposer, type InitialConfigType } from '@lexical/react/LexicalComposer'
import { ContentEditable } from '@lexical/react/LexicalContentEditable'
import { EditorRefPlugin } from '@lexical/react/LexicalEditorRefPlugin'
import { LexicalErrorBoundary } from '@lexical/react/LexicalErrorBoundary'
import { HistoryPlugin } from '@lexical/react/LexicalHistoryPlugin'
import { HorizontalRuleNode } from '@lexical/react/LexicalHorizontalRuleNode'
import { HorizontalRulePlugin } from '@lexical/react/LexicalHorizontalRulePlugin'
import { LinkPlugin } from '@lexical/react/LexicalLinkPlugin'
import { ListPlugin } from '@lexical/react/LexicalListPlugin'
import { MarkdownShortcutPlugin } from '@lexical/react/LexicalMarkdownShortcutPlugin'
import { OnChangePlugin } from '@lexical/react/LexicalOnChangePlugin'
import { RichTextPlugin } from '@lexical/react/LexicalRichTextPlugin'
import { TabIndentationPlugin } from '@lexical/react/LexicalTabIndentationPlugin'
import { TablePlugin } from '@lexical/react/LexicalTablePlugin'
import { CodeHighlightNode, CodeNode } from '@lexical/code'
import { AutoLinkNode, LinkNode } from '@lexical/link'
import { ListItemNode, ListNode } from '@lexical/list'
import { TRANSFORMERS } from '@lexical/markdown'
import { HeadingNode, QuoteNode } from '@lexical/rich-text'
import { TableCellNode, TableNode, TableRowNode } from '@lexical/table'
import { $getRoot, type EditorState, type LexicalEditor } from 'lexical'
import ToolbarPlugin from './ToolbarPlugin'
import editorTheme from './editorTheme'
import './docxEditor.css'

const URL_PATTERN = /((https?:\/\/(www\.)?)|(www\.))[-a-zA-Z0-9@:%._+~#=]{1,256}\.[a-zA-Z0-9()]{1,6}\b([-a-zA-Z0-9()@:%_+.~#?&//=]*)/
const EMAIL_PATTERN = /(([^<>()[\]\\.,;:\s@"]+(\.[^<>()[\]\\.,;:\s@"]+)*)|(".+"))@((\[[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}\])|(([a-zA-Z\-0-9]+\.)+[a-zA-Z]{2,}))/

const linkMatchers = [
  createLinkMatcherWithRegExp(URL_PATTERN, (text) => (text.startsWith('http') ? text : `https://${text}`)),
  createLinkMatcherWithRegExp(EMAIL_PATTERN, (text) => `mailto:${text}`),
]

function validateUrl(url: string) {
  try {
    const parsed = new URL(url)
    return ['http:', 'https:', 'mailto:', 'tel:'].includes(parsed.protocol)
  } catch {
    return false
  }
}

type DocxEditorProps = {
  documentId: string
  /** Called for content changes, with the update's tags so loads can be told apart from edits. */
  onChange?: (editorState: EditorState, tags: Set<string>) => void
  /** Shown at the end of the toolbar. */
  toolbarActions?: ReactNode
  /** Receives the Lexical editor so parts of the page outside the editor can read or select content. */
  editorRef?: RefObject<LexicalEditor | null>
  /** Where other editors' cursors are drawn, over the page (FR-1.2). */
  cursorsContainerRef?: RefObject<HTMLDivElement | null>
  /** The content is co-edited, which brings its own undo history covering only this user's edits. */
  isShared?: boolean
}

function DocxEditor({
  documentId,
  onChange,
  toolbarActions,
  editorRef,
  cursorsContainerRef,
  isShared = false,
}: DocxEditorProps) {
  const [wordCount, setWordCount] = useState(0)

  const initialConfig: InitialConfigType = {
    namespace: `spechub-docx-${documentId}`,
    theme: editorTheme,
    nodes: [
      HeadingNode,
      QuoteNode,
      ListNode,
      ListItemNode,
      LinkNode,
      AutoLinkNode,
      CodeNode,
      CodeHighlightNode,
      TableNode,
      TableRowNode,
      TableCellNode,
      HorizontalRuleNode,
    ],
    onError(error) {
      throw error
    },
  }

  function handleChange(editorState: EditorState, _editor: LexicalEditor, tags: Set<string>) {
    editorState.read(() => {
      const text = $getRoot().getTextContent().trim()
      setWordCount(text ? text.split(/\s+/).length : 0)
    })
    onChange?.(editorState, tags)
  }

  return (
    <LexicalComposer initialConfig={initialConfig} key={documentId}>
      <div className="flex h-full min-h-0 flex-col">
        <ToolbarPlugin actions={toolbarActions} />
        <div className="flex-1 overflow-y-auto bg-[#eceae6] px-4 py-8">
          <div className="docx-page">
            <RichTextPlugin
              contentEditable={(
                <ContentEditable
                  aria-label="Document body"
                  aria-placeholder="Start typing your document..."
                  className="min-h-[880px] outline-none"
                  placeholder={(
                    <p className="docx-placeholder">
                      Start typing your document...
                    </p>
                  )}
                />
              )}
              ErrorBoundary={LexicalErrorBoundary}
            />
            <div aria-hidden="true" ref={cursorsContainerRef} />
          </div>
        </div>
        <footer className="flex h-8 shrink-0 items-center justify-end border-t border-black/10 bg-white px-4 text-xs text-[#77747b]">
          {wordCount} {wordCount === 1 ? 'word' : 'words'}
        </footer>
      </div>
      <AutoFocusPlugin />
      {!isShared && <HistoryPlugin />}
      <ListPlugin />
      <CheckListPlugin />
      <LinkPlugin validateUrl={validateUrl} />
      <AutoLinkPlugin matchers={linkMatchers} />
      <ClickableLinkPlugin />
      <TablePlugin hasCellMerge hasCellBackgroundColor />
      <HorizontalRulePlugin />
      <TabIndentationPlugin />
      <MarkdownShortcutPlugin transformers={TRANSFORMERS} />
      <OnChangePlugin ignoreSelectionChange onChange={handleChange} />
      {editorRef && <EditorRefPlugin editorRef={editorRef} />}
    </LexicalComposer>
  )
}

export default DocxEditor
