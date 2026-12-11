import {
  AlignmentType,
  BorderStyle,
  Document,
  ExternalHyperlink,
  HeadingLevel,
  LevelFormat,
  Packer,
  Paragraph,
  ShadingType,
  Table,
  TableCell,
  TableRow,
  TextRun,
  WidthType,
  type IParagraphOptions,
  type IRunOptions,
  type ParagraphChild,
} from 'docx'
import { $isCodeNode } from '@lexical/code'
import { $isLinkNode } from '@lexical/link'
import { $isListItemNode, $isListNode, type ListItemNode, type ListNode } from '@lexical/list'
import { $isHorizontalRuleNode } from '@lexical/react/LexicalHorizontalRuleNode'
import { $isHeadingNode, $isQuoteNode } from '@lexical/rich-text'
import { $isTableCellNode, $isTableNode, $isTableRowNode, type TableNode } from '@lexical/table'
import {
  $getRoot,
  $isElementNode,
  $isLineBreakNode,
  $isTabNode,
  $isTextNode,
  type EditorState,
  type ElementFormatType,
  type ElementNode,
  type LexicalNode,
  type TextNode,
} from 'lexical'

const BULLET_REFERENCE = 'spechub-bullet'
const NUMBER_REFERENCE = 'spechub-number'
const INDENT_TWIPS = 720
const BODY_FONT = 'Calibri'
const BODY_SIZE = 22
const CODE_FONT = 'Consolas'

type BlockChild = Paragraph | Table

type ExportContext = {
  listInstance: number
}

type InheritedRun = Partial<Pick<IRunOptions, 'bold' | 'font' | 'size' | 'color'>>

const headingLevels = {
  h1: HeadingLevel.HEADING_1,
  h2: HeadingLevel.HEADING_2,
  h3: HeadingLevel.HEADING_3,
  h4: HeadingLevel.HEADING_4,
  h5: HeadingLevel.HEADING_5,
  h6: HeadingLevel.HEADING_6,
} as const

const bullets = ['•', '◦', '▪']

function parseStyle(style: string): Record<string, string> {
  return Object.fromEntries(style
    .split(';')
    .map((declaration) => declaration.split(':'))
    .filter((parts) => parts.length >= 2)
    .map(([property, ...value]) => [property.trim().toLowerCase(), value.join(':').trim()]))
}

/** Converts a CSS color (`#abc`, `#aabbcc`, `rgb()`/`rgba()`) to the `RRGGBB` form Word expects. */
export function toHexColor(value: string | undefined): string | undefined {
  if (!value) {
    return undefined
  }
  const color = value.trim().toLowerCase()
  const shortHex = /^#([0-9a-f])([0-9a-f])([0-9a-f])$/.exec(color)
  if (shortHex) {
    return shortHex.slice(1).map((digit) => digit + digit).join('').toUpperCase()
  }
  const hex = /^#([0-9a-f]{6})$/.exec(color)
  if (hex) {
    return hex[1].toUpperCase()
  }
  const rgb = /^rgba?\(\s*(\d+)[\s,]+(\d+)[\s,]+(\d+)(?:[\s,/]+([\d.]+%?))?\s*\)$/.exec(color)
  if (rgb) {
    const alpha = rgb[4] === undefined ? 1 : Number.parseFloat(rgb[4]) / (rgb[4].endsWith('%') ? 100 : 1)
    if (alpha === 0) {
      return undefined
    }
    return rgb.slice(1, 4)
      .map((channel) => Math.min(255, Number(channel)).toString(16).padStart(2, '0'))
      .join('')
      .toUpperCase()
  }
  return undefined
}

/** Converts a CSS font size to Word half-points. */
function toHalfPoints(value: string | undefined): number | undefined {
  const match = value ? /^([\d.]+)\s*(pt|px)?$/.exec(value.trim()) : null
  if (!match) {
    return undefined
  }
  const points = match[2] === 'px' ? Number(match[1]) * 0.75 : Number(match[1])
  return Number.isFinite(points) && points > 0 ? Math.round(points * 2) : undefined
}

function firstFontFamily(value: string | undefined): string | undefined {
  const family = value?.split(',')[0]?.trim().replace(/^['"]|['"]$/g, '')
  return family || undefined
}

function toAlignment(format: ElementFormatType) {
  switch (format) {
    case 'center':
      return AlignmentType.CENTER
    case 'right':
    case 'end':
      return AlignmentType.RIGHT
    case 'justify':
      return AlignmentType.JUSTIFIED
    case 'left':
    case 'start':
      return AlignmentType.LEFT
    default:
      return undefined
  }
}

function textRun(node: TextNode, inherited: InheritedRun, isLink: boolean): TextRun {
  const style = parseStyle(node.getStyle())
  const color = toHexColor(style.color)
  const background = toHexColor(style['background-color'])
  const isUnderlined = node.hasFormat('underline') || isLink
  return new TextRun({
    text: node.getTextContent(),
    bold: node.hasFormat('bold') || inherited.bold || undefined,
    italics: node.hasFormat('italic') || undefined,
    strike: node.hasFormat('strikethrough') || undefined,
    underline: isUnderlined ? {} : undefined,
    subScript: node.hasFormat('subscript') || undefined,
    superScript: node.hasFormat('superscript') || undefined,
    font: node.hasFormat('code') ? CODE_FONT : firstFontFamily(style['font-family']) ?? inherited.font,
    size: toHalfPoints(style['font-size']) ?? inherited.size,
    color: color ?? (isLink ? '0563C1' : inherited.color),
    shading: background
      ? { type: ShadingType.CLEAR, color: 'auto', fill: background }
      : node.hasFormat('highlight')
        ? { type: ShadingType.CLEAR, color: 'auto', fill: 'FFF2A8' }
        : undefined,
  })
}

/** Converts the inline children of a block (text, links, breaks, tabs) to docx runs. */
function inlineChildren(element: ElementNode, inherited: InheritedRun = {}, isLink = false): ParagraphChild[] {
  const children: ParagraphChild[] = []
  for (const child of element.getChildren()) {
    if ($isLineBreakNode(child)) {
      children.push(new TextRun({ break: 1 }))
    } else if ($isTabNode(child)) {
      children.push(new TextRun({ children: ['\t'], ...inherited }))
    } else if ($isTextNode(child)) {
      children.push(textRun(child, inherited, isLink))
    } else if ($isLinkNode(child)) {
      children.push(new ExternalHyperlink({
        link: child.getURL(),
        children: inlineChildren(child, inherited, true),
      }))
    } else if ($isElementNode(child) && child.isInline()) {
      children.push(...inlineChildren(child, inherited, isLink))
    }
  }
  return children
}

function paragraphOptions(element: ElementNode): Pick<IParagraphOptions, 'alignment' | 'indent'> {
  const indent = element.getIndent()
  return {
    alignment: toAlignment(element.getFormatType()),
    indent: indent > 0 ? { left: indent * INDENT_TWIPS } : undefined,
  }
}

function listBlocks(list: ListNode, level: number, instance: number, context: ExportContext): Paragraph[] {
  const listType = list.getListType()
  const paragraphs: Paragraph[] = []
  for (const item of list.getChildren()) {
    if (!$isListItemNode(item)) {
      continue
    }
    const nestedLists = item.getChildren().filter($isListNode)
    if (nestedLists.length > 0 && nestedLists.length === item.getChildrenSize()) {
      nestedLists.forEach((nested) => {
        paragraphs.push(...listBlocks(nested, level + 1, nested.getListType() === listType ? instance : ++context.listInstance, context))
      })
      continue
    }
    paragraphs.push(listItemParagraph(item as ListItemNode, listType, level, instance))
    nestedLists.forEach((nested) => {
      paragraphs.push(...listBlocks(nested, level + 1, ++context.listInstance, context))
    })
  }
  return paragraphs
}

function listItemParagraph(
  item: ListItemNode,
  listType: ReturnType<ListNode['getListType']>,
  level: number,
  instance: number,
): Paragraph {
  const runs = inlineChildren(item)
  const alignment = toAlignment(item.getFormatType())
  if (listType === 'check') {
    return new Paragraph({
      alignment,
      indent: { left: (level + 1) * INDENT_TWIPS, hanging: 360 },
      children: [new TextRun({ text: item.getChecked() ? '☒\t' : '☐\t' }), ...runs],
    })
  }
  return new Paragraph({
    alignment,
    numbering: {
      reference: listType === 'number' ? NUMBER_REFERENCE : BULLET_REFERENCE,
      level: Math.min(level, 8),
      instance,
    },
    children: runs,
  })
}

function tableBlock(table: TableNode, context: ExportContext): Table {
  const rows = table.getChildren().filter($isTableRowNode).map((row) => new TableRow({
    children: row.getChildren().filter($isTableCellNode).map((cell) => {
      const background = toHexColor(cell.getBackgroundColor() ?? undefined)
      const isHeader = cell.hasHeader()
      const content = blocks(cell.getChildren(), context, isHeader ? { bold: true } : {})
      return new TableCell({
        columnSpan: cell.getColSpan() > 1 ? cell.getColSpan() : undefined,
        rowSpan: cell.getRowSpan() > 1 ? cell.getRowSpan() : undefined,
        shading: background
          ? { type: ShadingType.CLEAR, color: 'auto', fill: background }
          : isHeader
            ? { type: ShadingType.CLEAR, color: 'auto', fill: 'F2F2F2' }
            : undefined,
        children: content.length > 0 ? content : [new Paragraph({})],
      })
    }),
  }))
  return new Table({ rows, width: { size: 100, type: WidthType.PERCENTAGE } })
}

function codeBlock(element: ElementNode): Paragraph {
  const runs: TextRun[] = []
  for (const child of element.getChildren()) {
    if ($isLineBreakNode(child)) {
      runs.push(new TextRun({ break: 1 }))
    } else {
      runs.push(new TextRun({ text: child.getTextContent(), font: CODE_FONT, size: 20 }))
    }
  }
  return new Paragraph({
    shading: { type: ShadingType.CLEAR, color: 'auto', fill: 'F4F3F1' },
    spacing: { before: 120, after: 120 },
    children: runs,
  })
}

/** Converts block-level Lexical nodes to docx paragraphs and tables. */
function blocks(nodes: LexicalNode[], context: ExportContext, inherited: InheritedRun = {}): BlockChild[] {
  const output: BlockChild[] = []
  for (const node of nodes) {
    if ($isHeadingNode(node)) {
      output.push(new Paragraph({
        heading: headingLevels[node.getTag()],
        ...paragraphOptions(node),
        children: inlineChildren(node),
      }))
    } else if ($isQuoteNode(node)) {
      output.push(new Paragraph({
        style: 'Quote',
        ...paragraphOptions(node),
        children: inlineChildren(node),
      }))
    } else if ($isListNode(node)) {
      output.push(...listBlocks(node, 0, ++context.listInstance, context))
    } else if ($isCodeNode(node)) {
      output.push(codeBlock(node))
    } else if ($isTableNode(node)) {
      output.push(tableBlock(node, context))
      output.push(new Paragraph({}))
    } else if ($isHorizontalRuleNode(node)) {
      output.push(new Paragraph({
        border: { bottom: { style: BorderStyle.SINGLE, size: 6, color: 'BFBFBF', space: 1 } },
      }))
    } else if ($isElementNode(node)) {
      output.push(new Paragraph({
        ...paragraphOptions(node),
        children: inlineChildren(node, inherited),
      }))
    }
  }
  return output
}

function numberingLevels(format: 'bullet' | 'number') {
  return Array.from({ length: 9 }, (_, level) => ({
    level,
    format: format === 'bullet' ? LevelFormat.BULLET : LevelFormat.DECIMAL,
    text: format === 'bullet' ? bullets[level % bullets.length] : `%${level + 1}.`,
    alignment: AlignmentType.LEFT,
    style: {
      paragraph: { indent: { left: (level + 1) * INDENT_TWIPS, hanging: 360 } },
    },
  }))
}

export type DocxExportOptions = {
  /** Printed at the top of the document, for example when it is not the approved version (FR-2.7). */
  warning?: string | null
}

/** Builds a .docx file from the editor's current content. */
export async function exportDocx(editorState: EditorState, options: DocxExportOptions = {}): Promise<Blob> {
  const context: ExportContext = { listInstance: 0 }
  const children: BlockChild[] = editorState.read(() => blocks($getRoot().getChildren(), context))
  if (options.warning) {
    children.unshift(new Paragraph({
      border: { bottom: { style: BorderStyle.SINGLE, size: 6, color: 'B42318', space: 4 } },
      spacing: { after: 240 },
      children: [
        new TextRun({ text: 'Warning: ', bold: true, color: 'B42318' }),
        new TextRun({ text: options.warning, color: 'B42318' }),
      ],
    }))
  }

  const document = new Document({
    creator: 'SpecHub',
    styles: {
      default: {
        document: { run: { font: BODY_FONT, size: BODY_SIZE } },
      },
      paragraphStyles: [
        {
          id: 'Quote',
          name: 'Quote',
          basedOn: 'Normal',
          next: 'Normal',
          run: { italics: true, color: '595959' },
          paragraph: {
            indent: { left: 360 },
            border: { left: { style: BorderStyle.SINGLE, size: 18, color: 'C9C7CC', space: 8 } },
          },
        },
      ],
    },
    numbering: {
      config: [
        { reference: BULLET_REFERENCE, levels: numberingLevels('bullet') },
        { reference: NUMBER_REFERENCE, levels: numberingLevels('number') },
      ],
    },
    sections: [{ children: children.length > 0 ? children : [new Paragraph({})] }],
  })

  return Packer.toBlob(document)
}
