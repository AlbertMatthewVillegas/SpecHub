import { useCallback, useEffect, useState, type ReactNode } from 'react'
import { useLexicalComposerContext } from '@lexical/react/LexicalComposerContext'
import { INSERT_HORIZONTAL_RULE_COMMAND } from '@lexical/react/LexicalHorizontalRuleNode'
import { $createCodeNode, $isCodeNode } from '@lexical/code'
import { $isLinkNode, TOGGLE_LINK_COMMAND } from '@lexical/link'
import {
  $isListNode,
  INSERT_CHECK_LIST_COMMAND,
  INSERT_ORDERED_LIST_COMMAND,
  INSERT_UNORDERED_LIST_COMMAND,
  ListNode,
  REMOVE_LIST_COMMAND,
} from '@lexical/list'
import { $createHeadingNode, $createQuoteNode, $isHeadingNode, type HeadingTagType } from '@lexical/rich-text'
import { $getSelectionStyleValueForProperty, $patchStyleText, $setBlocksType } from '@lexical/selection'
import { INSERT_TABLE_COMMAND } from '@lexical/table'
import { $getNearestNodeOfType } from '@lexical/utils'
import {
  $createParagraphNode,
  $findMatchingParent,
  $getSelection,
  $isElementNode,
  $isRangeSelection,
  $isRootOrShadowRoot,
  $isTextNode,
  CAN_REDO_COMMAND,
  CAN_UNDO_COMMAND,
  COMMAND_PRIORITY_CRITICAL,
  FORMAT_ELEMENT_COMMAND,
  FORMAT_TEXT_COMMAND,
  INDENT_CONTENT_COMMAND,
  OUTDENT_CONTENT_COMMAND,
  REDO_COMMAND,
  SELECTION_CHANGE_COMMAND,
  UNDO_COMMAND,
  mergeRegister,
  type ElementFormatType,
  type TextFormatType,
} from 'lexical'
import {
  AlignCenter,
  AlignJustify,
  AlignLeft,
  AlignRight,
  Bold,
  Code,
  Highlighter,
  IndentDecrease,
  IndentIncrease,
  Italic,
  Link,
  Minus,
  Redo2,
  RemoveFormatting,
  Strikethrough,
  Subscript,
  Superscript,
  Table,
  Type,
  Underline,
  Undo2,
} from 'lucide-react'
import DocxFileActions from './docx/DocxFileActions'

const blockTypes = {
  paragraph: 'Normal',
  h1: 'Heading 1',
  h2: 'Heading 2',
  h3: 'Heading 3',
  h4: 'Heading 4',
  bullet: 'Bulleted list',
  number: 'Numbered list',
  check: 'Checklist',
  quote: 'Quote',
  code: 'Code block',
} as const

type BlockType = keyof typeof blockTypes

const fontFamilies = ['Calibri', 'Arial', 'Cambria', 'Georgia', 'Times New Roman', 'Verdana', 'Courier New']
const fontSizes = ['8pt', '9pt', '10pt', '11pt', '12pt', '14pt', '16pt', '18pt', '20pt', '24pt', '28pt', '36pt']
const textFormats = ['bold', 'italic', 'underline', 'strikethrough', 'subscript', 'superscript', 'code'] as const
type ToolbarTextFormat = typeof textFormats[number]

const defaultFontFamily = 'Calibri'
const defaultFontSize = '11pt'

type ToolbarButtonProps = {
  label: string
  onClick: () => void
  isActive?: boolean
  disabled?: boolean
  children: ReactNode
}

function ToolbarButton({ label, onClick, isActive = false, disabled = false, children }: ToolbarButtonProps) {
  return (
    <button
      aria-label={label}
      aria-pressed={isActive}
      className={`grid size-8 shrink-0 place-items-center rounded-md text-[#3d3b40] transition hover:bg-[#eef3ea] disabled:cursor-not-allowed disabled:opacity-35 disabled:hover:bg-transparent ${
        isActive ? 'bg-[#dfeedd] text-[#26443c]' : ''
      }`}
      disabled={disabled}
      onClick={onClick}
      onMouseDown={(event) => event.preventDefault()}
      title={label}
      type="button"
    >
      {children}
    </button>
  )
}

function Divider() {
  return <span aria-hidden="true" className="mx-1 h-6 w-px shrink-0 bg-black/10" />
}

const selectClassName = 'h-8 shrink-0 rounded-md border border-black/10 bg-white px-2 text-xs text-[#3d3b40] outline-none focus:border-[#547462]'

type ToolbarPluginProps = {
  documentTitle: string
}

function ToolbarPlugin({ documentTitle }: ToolbarPluginProps) {
  const [editor] = useLexicalComposerContext()
  const [canUndo, setCanUndo] = useState(false)
  const [canRedo, setCanRedo] = useState(false)
  const [blockType, setBlockType] = useState<BlockType>('paragraph')
  const [alignment, setAlignment] = useState<ElementFormatType>('left')
  const [activeFormats, setActiveFormats] = useState<Set<ToolbarTextFormat>>(new Set())
  const [isLink, setIsLink] = useState(false)
  const [fontFamily, setFontFamily] = useState(defaultFontFamily)
  const [fontSize, setFontSize] = useState(defaultFontSize)
  const [fontColor, setFontColor] = useState('#1f1f1f')
  const [highlightColor, setHighlightColor] = useState('#fff2a8')

  const updateToolbar = useCallback(() => {
    const selection = $getSelection()
    if (!$isRangeSelection(selection)) {
      return
    }

    setActiveFormats(new Set(textFormats.filter((format) => selection.hasFormat(format))))

    const anchorNode = selection.anchor.getNode()
    const topLevelElement = anchorNode.getKey() === 'root'
      ? anchorNode
      : $findMatchingParent(anchorNode, (node) => {
          const parent = node.getParent()
          return parent !== null && $isRootOrShadowRoot(parent)
        }) ?? anchorNode.getTopLevelElementOrThrow()

    if ($isListNode(topLevelElement)) {
      const parentList = $getNearestNodeOfType(anchorNode, ListNode)
      setBlockType((parentList ?? topLevelElement).getListType())
    } else if ($isHeadingNode(topLevelElement)) {
      setBlockType(topLevelElement.getTag() as BlockType)
    } else if ($isCodeNode(topLevelElement)) {
      setBlockType('code')
    } else if (topLevelElement.getType() === 'quote') {
      setBlockType('quote')
    } else {
      setBlockType('paragraph')
    }

    const alignedElement = $isElementNode(anchorNode)
      ? anchorNode
      : $findMatchingParent(anchorNode, (node) => $isElementNode(node) && !node.isInline())
    setAlignment(($isElementNode(alignedElement) && alignedElement.getFormatType()) || 'left')

    const node = selection.anchor.getNode()
    setIsLink($isLinkNode(node.getParent()) || $isLinkNode(node))

    setFontFamily($getSelectionStyleValueForProperty(selection, 'font-family', defaultFontFamily))
    setFontSize($getSelectionStyleValueForProperty(selection, 'font-size', defaultFontSize))
    setFontColor($getSelectionStyleValueForProperty(selection, 'color', '#1f1f1f'))
    setHighlightColor($getSelectionStyleValueForProperty(selection, 'background-color', '#fff2a8'))
  }, [])

  useEffect(() => mergeRegister(
    editor.registerUpdateListener(({ editorState }) => {
      editorState.read(updateToolbar)
    }),
    editor.registerCommand(
      SELECTION_CHANGE_COMMAND,
      () => {
        updateToolbar()
        return false
      },
      COMMAND_PRIORITY_CRITICAL,
    ),
    editor.registerCommand(
      CAN_UNDO_COMMAND,
      (payload) => {
        setCanUndo(payload)
        return false
      },
      COMMAND_PRIORITY_CRITICAL,
    ),
    editor.registerCommand(
      CAN_REDO_COMMAND,
      (payload) => {
        setCanRedo(payload)
        return false
      },
      COMMAND_PRIORITY_CRITICAL,
    ),
  ), [editor, updateToolbar])

  function formatBlock(nextType: BlockType) {
    if (nextType === blockType) {
      return
    }
    if (nextType === 'bullet') {
      editor.dispatchCommand(INSERT_UNORDERED_LIST_COMMAND, undefined)
      return
    }
    if (nextType === 'number') {
      editor.dispatchCommand(INSERT_ORDERED_LIST_COMMAND, undefined)
      return
    }
    if (nextType === 'check') {
      editor.dispatchCommand(INSERT_CHECK_LIST_COMMAND, undefined)
      return
    }
    if (blockType === 'bullet' || blockType === 'number' || blockType === 'check') {
      editor.dispatchCommand(REMOVE_LIST_COMMAND, undefined)
    }

    editor.update(() => {
      const selection = $getSelection()
      if (!$isRangeSelection(selection)) {
        return
      }
      if (nextType === 'paragraph') {
        $setBlocksType(selection, () => $createParagraphNode())
      } else if (nextType === 'quote') {
        $setBlocksType(selection, () => $createQuoteNode())
      } else if (nextType === 'code') {
        $setBlocksType(selection, () => $createCodeNode())
      } else {
        $setBlocksType(selection, () => $createHeadingNode(nextType as HeadingTagType))
      }
    })
  }

  function applyStyle(styles: Record<string, string>) {
    editor.update(() => {
      const selection = $getSelection()
      if ($isRangeSelection(selection)) {
        $patchStyleText(selection, styles)
      }
    })
  }

  function toggleLink() {
    if (isLink) {
      editor.dispatchCommand(TOGGLE_LINK_COMMAND, null)
      return
    }
    const url = window.prompt('Link address', 'https://')
    if (url && url.trim() && url.trim() !== 'https://') {
      editor.dispatchCommand(TOGGLE_LINK_COMMAND, url.trim())
    }
  }

  function clearFormatting() {
    editor.update(() => {
      const selection = $getSelection()
      if (!$isRangeSelection(selection)) {
        return
      }
      selection.getNodes().forEach((node) => {
        if ($isTextNode(node)) {
          node.setFormat(0)
          node.setStyle('')
        }
      })
      $setBlocksType(selection, () => $createParagraphNode())
    })
  }

  function formatText(format: TextFormatType) {
    editor.dispatchCommand(FORMAT_TEXT_COMMAND, format)
  }

  function align(format: ElementFormatType) {
    editor.dispatchCommand(FORMAT_ELEMENT_COMMAND, format)
  }

  const isActive = (format: ToolbarTextFormat) => activeFormats.has(format)

  return (
    <div
      aria-label="Formatting"
      className="flex flex-wrap items-center gap-x-0.5 gap-y-1 border-b border-black/10 bg-white px-3 py-1.5"
      role="toolbar"
    >
      <ToolbarButton disabled={!canUndo} label="Undo" onClick={() => editor.dispatchCommand(UNDO_COMMAND, undefined)}>
        <Undo2 aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton disabled={!canRedo} label="Redo" onClick={() => editor.dispatchCommand(REDO_COMMAND, undefined)}>
        <Redo2 aria-hidden="true" size={16} />
      </ToolbarButton>
      <Divider />

      <select
        aria-label="Paragraph style"
        className={`${selectClassName} w-32`}
        onChange={(event) => formatBlock(event.target.value as BlockType)}
        value={blockType}
      >
        {Object.entries(blockTypes).map(([value, label]) => (
          <option key={value} value={value}>{label}</option>
        ))}
      </select>
      <select
        aria-label="Font"
        className={`${selectClassName} ml-1 w-32`}
        onChange={(event) => applyStyle({ 'font-family': event.target.value })}
        value={fontFamilies.includes(fontFamily) ? fontFamily : ''}
      >
        {!fontFamilies.includes(fontFamily) && <option value="">{fontFamily || 'Mixed'}</option>}
        {fontFamilies.map((family) => (
          <option key={family} style={{ fontFamily: family }} value={family}>{family}</option>
        ))}
      </select>
      <select
        aria-label="Font size"
        className={`${selectClassName} ml-1 w-[68px]`}
        onChange={(event) => applyStyle({ 'font-size': event.target.value })}
        value={fontSizes.includes(fontSize) ? fontSize : ''}
      >
        {!fontSizes.includes(fontSize) && <option value="">{fontSize || '—'}</option>}
        {fontSizes.map((size) => (
          <option key={size} value={size}>{size.replace('pt', '')}</option>
        ))}
      </select>
      <Divider />

      <ToolbarButton isActive={isActive('bold')} label="Bold (Ctrl+B)" onClick={() => formatText('bold')}>
        <Bold aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={isActive('italic')} label="Italic (Ctrl+I)" onClick={() => formatText('italic')}>
        <Italic aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={isActive('underline')} label="Underline (Ctrl+U)" onClick={() => formatText('underline')}>
        <Underline aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={isActive('strikethrough')} label="Strikethrough" onClick={() => formatText('strikethrough')}>
        <Strikethrough aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={isActive('subscript')} label="Subscript" onClick={() => formatText('subscript')}>
        <Subscript aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={isActive('superscript')} label="Superscript" onClick={() => formatText('superscript')}>
        <Superscript aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={isActive('code')} label="Inline code" onClick={() => formatText('code')}>
        <Code aria-hidden="true" size={16} />
      </ToolbarButton>
      <label
        className="relative grid size-8 shrink-0 cursor-pointer place-items-center rounded-md hover:bg-[#eef3ea]"
        title="Font color"
      >
        <Type aria-hidden="true" size={16} style={{ color: fontColor }} />
        <span aria-hidden="true" className="absolute bottom-1 h-0.5 w-4 rounded" style={{ backgroundColor: fontColor }} />
        <input
          aria-label="Font color"
          className="absolute inset-0 cursor-pointer opacity-0"
          onChange={(event) => applyStyle({ color: event.target.value })}
          type="color"
          value={fontColor.startsWith('#') ? fontColor : '#1f1f1f'}
        />
      </label>
      <label
        className="relative grid size-8 shrink-0 cursor-pointer place-items-center rounded-md hover:bg-[#eef3ea]"
        title="Highlight color"
      >
        <Highlighter aria-hidden="true" size={16} />
        <span aria-hidden="true" className="absolute bottom-1 h-0.5 w-4 rounded" style={{ backgroundColor: highlightColor }} />
        <input
          aria-label="Highlight color"
          className="absolute inset-0 cursor-pointer opacity-0"
          onChange={(event) => applyStyle({ 'background-color': event.target.value })}
          type="color"
          value={highlightColor.startsWith('#') ? highlightColor : '#fff2a8'}
        />
      </label>
      <ToolbarButton isActive={isLink} label={isLink ? 'Remove link' : 'Insert link'} onClick={toggleLink}>
        <Link aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton label="Clear formatting" onClick={clearFormatting}>
        <RemoveFormatting aria-hidden="true" size={16} />
      </ToolbarButton>
      <Divider />

      <ToolbarButton isActive={alignment === 'left' || alignment === 'start' || alignment === ''} label="Align left" onClick={() => align('left')}>
        <AlignLeft aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={alignment === 'center'} label="Center" onClick={() => align('center')}>
        <AlignCenter aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={alignment === 'right' || alignment === 'end'} label="Align right" onClick={() => align('right')}>
        <AlignRight aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton isActive={alignment === 'justify'} label="Justify" onClick={() => align('justify')}>
        <AlignJustify aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton label="Decrease indent" onClick={() => editor.dispatchCommand(OUTDENT_CONTENT_COMMAND, undefined)}>
        <IndentDecrease aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton label="Increase indent" onClick={() => editor.dispatchCommand(INDENT_CONTENT_COMMAND, undefined)}>
        <IndentIncrease aria-hidden="true" size={16} />
      </ToolbarButton>
      <Divider />

      <ToolbarButton
        label="Insert 3 × 3 table"
        onClick={() => editor.dispatchCommand(INSERT_TABLE_COMMAND, { columns: '3', rows: '3' })}
      >
        <Table aria-hidden="true" size={16} />
      </ToolbarButton>
      <ToolbarButton
        label="Insert horizontal line"
        onClick={() => editor.dispatchCommand(INSERT_HORIZONTAL_RULE_COMMAND, undefined)}
      >
        <Minus aria-hidden="true" size={16} />
      </ToolbarButton>
      <DocxFileActions fileName={documentTitle} />
    </div>
  )
}

export default ToolbarPlugin
