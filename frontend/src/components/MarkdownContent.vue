<script setup>
import { computed } from 'vue'
import { renderMarkdown } from '../utils/markdown'

/**
 * 大模型回答的统一 Markdown 排版组件。
 * 智能助手消息与宠物服务建议报告共用，避免两处各写一套渲染/样式。
 */
const props = defineProps({
  content: { type: String, default: '' },
  streaming: { type: Boolean, default: false }
})

const html = computed(() => renderMarkdown(props.content))
</script>

<template>
  <div class="md" :class="{ 'is-streaming': streaming }" v-html="html"></div>
</template>

<style>
/* 内容由 v-html 生成，不能用 scoped；统一挂在 .md 前缀下，避免污染其他页面 */
.md {
  font-size: inherit;
  line-height: inherit;
  color: inherit;
  word-break: break-word;
  overflow-wrap: anywhere;
}
.md > :first-child { margin-top: 0; }
.md > :last-child { margin-bottom: 0; }
.md p { margin: 0 0 .65em; }
.md h1, .md h2, .md h3, .md h4, .md h5, .md h6 {
  margin: 1.1em 0 .45em;
  color: #18181b;
  font-weight: 800;
  line-height: 1.35;
  letter-spacing: -.01em;
}
.md h1 { font-size: 1.45em; }
.md h2 { font-size: 1.25em; }
.md h3 { font-size: 1.12em; }
.md h4, .md h5, .md h6 { font-size: 1.02em; }
.md strong { font-weight: 700; color: #18181b; }
.md em { font-style: italic; }
.md a {
  color: #2b5c96;
  text-decoration: underline;
  text-underline-offset: 2px;
  word-break: break-all;
}
.md ul, .md ol { margin: .5em 0 .7em; padding-left: 1.35em; }
.md li { margin: .28em 0; }
.md li > p { margin: 0 0 .3em; }
.md li > p:last-child { margin-bottom: 0; }
.md li::marker { color: #a1a1aa; }
.md blockquote {
  margin: .7em 0;
  padding: .35em .85em;
  border-left: 3px solid var(--mkp-accent, #e4572e);
  border-radius: 0 8px 8px 0;
  background: rgba(228, 87, 46, .06);
  color: #52525b;
}
.md blockquote > :last-child { margin-bottom: 0; }
.md code {
  padding: 1px 5px;
  border-radius: 5px;
  background: rgba(0, 0, 0, .055);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: .88em;
}
.md pre {
  margin: .7em 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: #f4f4f5;
  border: 1px solid rgba(0, 0, 0, .06);
  overflow-x: auto;
  line-height: 1.6;
}
.md pre code { padding: 0; background: transparent; font-size: .85em; }
.md hr { margin: .9em 0; border: none; border-top: 1px solid rgba(0, 0, 0, .08); }
.md table {
  display: block;
  width: 100%;
  margin: .7em 0;
  border-collapse: collapse;
  overflow-x: auto;
  font-size: .95em;
}
.md th, .md td {
  padding: 5px 9px;
  border: 1px solid rgba(0, 0, 0, .09);
  text-align: left;
  vertical-align: top;
}
.md th { background: rgba(0, 0, 0, .035); font-weight: 700; color: #18181b; }

/* 流式输出光标：跟在最后一个块级内容的末尾 */
.md.is-streaming > :last-child:not(ul):not(ol):not(table)::after,
.md.is-streaming > ul:last-child > li:last-child::after,
.md.is-streaming > ol:last-child > li:last-child::after {
  content: "";
  display: inline-block;
  width: 2px;
  height: 1em;
  margin-left: 2px;
  vertical-align: -0.15em;
  background: var(--mkp-accent, #e4572e);
  animation: md-blink .9s steps(1) infinite;
}
@keyframes md-blink { 50% { opacity: 0; } }

@media (prefers-reduced-motion: reduce) {
  .md.is-streaming > :last-child::after,
  .md.is-streaming > ul:last-child > li:last-child::after,
  .md.is-streaming > ol:last-child > li:last-child::after { animation: none; }
}
</style>
