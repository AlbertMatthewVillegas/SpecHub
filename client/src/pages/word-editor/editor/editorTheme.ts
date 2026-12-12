import type { EditorThemeClasses } from 'lexical'

const editorTheme: EditorThemeClasses = {
  paragraph: 'docx-paragraph',
  quote: 'docx-quote',
  heading: {
    h1: 'docx-h1',
    h2: 'docx-h2',
    h3: 'docx-h3',
    h4: 'docx-h4',
  },
  list: {
    ul: 'docx-ul',
    ol: 'docx-ol',
    listitem: 'docx-listitem',
    listitemChecked: 'docx-listitem-checked',
    listitemUnchecked: 'docx-listitem-unchecked',
    nested: {
      listitem: 'docx-nested-listitem',
    },
    checklist: 'docx-checklist',
  },
  link: 'docx-link',
  code: 'docx-code',
  table: 'docx-table',
  tableCell: 'docx-table-cell',
  tableCellHeader: 'docx-table-cell-header',
  tableSelection: 'docx-table-selection',
  hr: 'docx-hr',
  text: {
    bold: 'docx-bold',
    italic: 'docx-italic',
    underline: 'docx-underline',
    strikethrough: 'docx-strikethrough',
    underlineStrikethrough: 'docx-underline-strikethrough',
    code: 'docx-inline-code',
    subscript: 'docx-subscript',
    superscript: 'docx-superscript',
    highlight: 'docx-highlight',
  },
}

export default editorTheme
