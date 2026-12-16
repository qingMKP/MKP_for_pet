import { marked } from 'marked'
import DOMPurify from 'dompurify'

/* ================================================================
 * 大模型输出的 Markdown 渲染工具（智能助手 / 宠物服务共用）。
 * - marked 负责排版：标题、加粗、列表、表格、代码块等
 * - DOMPurify 负责清理模型输出里的原始 HTML，避免 XSS
 * - 链接统一在新标签页打开；禁止 style 与 img，避免模型输出意外改写页面样式/加载外链图片
 * ================================================================ */
let hookInstalled = false

function installLinkHook () {
  if (hookInstalled) return
  hookInstalled = true
  DOMPurify.addHook('afterSanitizeAttributes', (node) => {
    if (node.tagName === 'A') {
      node.setAttribute('target', '_blank')
      node.setAttribute('rel', 'noopener noreferrer')
    }
  })
}

export function renderMarkdown (source) {
  const text = source == null ? '' : String(source)
  if (!text.trim()) return ''
  installLinkHook()
  const raw = marked.parse(text, { async: false, gfm: true, breaks: true })
  return DOMPurify.sanitize(raw, {
    FORBID_ATTR: ['style'],
    FORBID_TAGS: ['img']
  })
}
