<template>
  <div class="message" :class="{ 'message-user': isUser }">
    <div class="avatar">
      <UserCircleIcon v-if="isUser" class="avatar-icon user" />
      <SparklesIcon v-else class="avatar-icon assistant" />
    </div>
    <div class="bubble">
      <div class="bubble-content">
        <div class="text" ref="contentRef" v-if="isUser">{{ message.content }}</div>
        <div class="text markdown-body" ref="contentRef" v-else v-html="processedContent"></div>
      </div>
      <div class="bubble-footer">
        <button class="copy-btn" @click="copyContent" :title="copyTitle">
          <CheckIcon v-if="copied" class="icon copied" />
          <DocumentDuplicateIcon v-else class="icon" />
        </button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, nextTick, ref, watch } from 'vue'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import { UserCircleIcon, SparklesIcon, DocumentDuplicateIcon, CheckIcon } from '@heroicons/vue/24/outline'
import hljs from 'highlight.js'
import 'highlight.js/styles/github-dark.css'

const contentRef = ref(null)
const copied = ref(false)
const copyTitle = computed(() => copied.value ? '已复制' : '复制')

marked.setOptions({ breaks: true, gfm: true, sanitize: false })

const processContent = (content) => {
  if (!content) return ''
  let result = ''
  let inThink = false
  let block = ''

  for (let i = 0; i < content.length; i++) {
    if (content.slice(i, i + 7) === '<think>') {
      inThink = true
      if (block) { result += marked.parse(block); block = '' }
      i += 6; continue
    }
    if (content.slice(i, i + 8) === '</think>') {
      inThink = false
      result += `<div class="think-block">${marked.parse(block)}</div>`
      block = ''; i += 7; continue
    }
    block += content[i]
  }
  if (block) {
    result += inThink ? `<div class="think-block">${marked.parse(block)}</div>` : marked.parse(block)
  }

  const cleanHtml = DOMPurify.sanitize(result, {
    ADD_TAGS: ['think', 'code', 'pre', 'span'],
    ADD_ATTR: ['class', 'language']
  })

  const div = document.createElement('div')
  div.innerHTML = cleanHtml
  div.querySelectorAll('pre').forEach(pre => {
    const code = pre.querySelector('code')
    if (code) {
      const wrapper = document.createElement('div')
      wrapper.className = 'code-wrapper'
      const copyBtn = document.createElement('button')
      copyBtn.className = 'code-copy-btn'
      copyBtn.title = '复制代码'
      copyBtn.innerHTML = `<svg xmlns="http://www.w3.org/2000/svg" width="16" height="16" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z" /></svg>`
      const msg = document.createElement('div')
      msg.className = 'copy-msg'
      msg.textContent = '已复制'
      wrapper.appendChild(copyBtn)
      wrapper.appendChild(pre.cloneNode(true))
      wrapper.appendChild(msg)
      pre.parentNode.replaceChild(wrapper, pre)
    }
  })
  return div.innerHTML
}

const processedContent = computed(() => {
  if (!props.message.content) return ''
  return processContent(props.message.content)
})

const setupCodeButtons = () => {
  if (!contentRef.value) return
  contentRef.value.querySelectorAll('.code-wrapper').forEach(wrapper => {
    const btn = wrapper.querySelector('.code-copy-btn')
    const code = wrapper.querySelector('code')
    const msg = wrapper.querySelector('.copy-msg')
    if (!btn || !code) return
    const newBtn = btn.cloneNode(true)
    btn.parentNode.replaceChild(newBtn, btn)
    newBtn.addEventListener('click', async (e) => {
      e.preventDefault(); e.stopPropagation()
      try {
        await navigator.clipboard.writeText(code.textContent || '')
        if (msg) { msg.classList.add('show'); setTimeout(() => msg.classList.remove('show'), 2000) }
      } catch {}
    })
  })
}

const highlightCode = async () => {
  await nextTick()
  if (contentRef.value) {
    contentRef.value.querySelectorAll('pre code').forEach(block => hljs.highlightElement(block))
    setupCodeButtons()
  }
}

const props = defineProps({
  message: { type: Object, required: true },
  isStream: { type: Boolean, default: false }
})

const isUser = computed(() => props.message.role === 'user')

const copyContent = async () => {
  try {
    let text = props.message.content
    if (!isUser.value && contentRef.value) {
      const temp = document.createElement('div')
      temp.innerHTML = processedContent.value
      text = temp.textContent || temp.innerText || ''
    }
    await navigator.clipboard.writeText(text)
    copied.value = true
    setTimeout(() => { copied.value = false }, 3000)
  } catch {}
}

watch(() => props.message.content, () => { if (!isUser.value) highlightCode() })
onMounted(() => { if (!isUser.value) highlightCode() })
</script>

<style scoped lang="scss">
.message {
  display: flex;
  gap: 0.875rem;
  margin-bottom: 1.25rem;
  animation: msgIn 0.3s ease;

  &.message-user {
    flex-direction: row-reverse;

    .bubble {
      align-items: flex-end;

      .bubble-content .text {
        background: var(--color-primary);
        color: #fff;
        border-radius: var(--radius-md) var(--radius-md) 4px var(--radius-md);
      }

      .bubble-footer {
        justify-content: flex-end;
      }
    }
  }

  .avatar {
    flex-shrink: 0;
    width: 36px;
    height: 36px;

    .avatar-icon {
      width: 100%;
      height: 100%;
      padding: 6px;
      border-radius: var(--radius-sm);

      &.user {
        color: var(--color-primary);
        background: var(--color-primary-light);
      }

      &.assistant {
        color: var(--color-purple);
        background: rgba(139, 92, 246, 0.1);
      }
    }
  }

  .bubble {
    display: flex;
    flex-direction: column;
    gap: 0.25rem;
    max-width: 75%;
    min-width: 0;

    .bubble-content .text {
      padding: 0.875rem 1.125rem;
      background: var(--bg-base);
      color: var(--text-primary);
      border-radius: var(--radius-md) var(--radius-md) var(--radius-md) 4px;
      line-height: 1.65;
      font-size: 0.925rem;
      border: 1px solid var(--border-color);

      &.markdown-body {
        :deep(p) { margin: 0.4rem 0; &:first-child { margin-top: 0; } &:last-child { margin-bottom: 0; } }
        :deep(ul), :deep(ol) { margin: 0.4rem 0; padding-left: 1.5rem; }
        :deep(li) { margin: 0.15rem 0; }
        :deep(code) { background: var(--border-color); padding: 0.15em 0.4em; border-radius: 3px; font-size: 0.875em; font-family: var(--font-mono); }
        :deep(pre code) { background: transparent; padding: 0; }
        :deep(table) { border-collapse: collapse; margin: 0.5rem 0; width: 100%; }
        :deep(th), :deep(td) { border: 1px solid var(--border-color); padding: 0.5rem; text-align: left; }
        :deep(th) { background: var(--bg-base); }
        :deep(blockquote) { margin: 0.4rem 0; padding-left: 0.875rem; border-left: 3px solid var(--color-primary); color: var(--text-secondary); }

        :deep(.think-block) {
          position: relative;
          padding: 0.75rem 1rem 0.75rem 1.25rem;
          margin: 0.5rem 0;
          font-style: italic;
          border-left: 3px solid var(--text-muted);
          background: var(--bg-base);
          border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
          font-size: 0.875rem;
          color: var(--text-secondary);

          &::before {
            content: '思考过程';
            position: absolute;
            top: -0.6rem;
            left: 1rem;
            padding: 0 0.5rem;
            font-size: 0.7rem;
            background: var(--bg-surface);
            border-radius: 3px;
            color: var(--text-muted);
            font-style: normal;
            font-weight: 500;
          }
        }

        :deep(.code-wrapper) {
          position: relative;
          margin: 0.75rem 0;
          border-radius: var(--radius-sm);
          overflow: hidden;
          border: 1px solid var(--border-color);

          .code-copy-btn {
            position: absolute;
            top: 0.5rem;
            right: 0.5rem;
            background: rgba(255, 255, 255, 0.08);
            border: none;
            color: rgba(255, 255, 255, 0.7);
            cursor: pointer;
            padding: 0.35rem;
            border-radius: 4px;
            display: flex;
            opacity: 0;
            transition: all 0.2s ease;
            z-index: 2;
            &:hover { background: rgba(255, 255, 255, 0.18); color: #fff; }
          }

          &:hover .code-copy-btn { opacity: 1; }

          pre {
            margin: 0;
            padding: 1rem;
            background: #1e1e1e;
            overflow-x: auto;

            code { font-family: var(--font-mono); font-size: 0.85rem; line-height: 1.6; }
          }

          .copy-msg {
            position: absolute;
            top: 0.5rem;
            right: 0.5rem;
            background: rgba(34, 197, 94, 0.9);
            color: #fff;
            padding: 0.25rem 0.5rem;
            border-radius: 4px;
            font-size: 0.75rem;
            opacity: 0;
            transform: translateY(-8px);
            transition: all 0.25s ease;
            pointer-events: none;
            z-index: 3;
            &.show { opacity: 1; transform: translateY(0); }
          }
        }
      }
    }

    .bubble-footer {
      display: flex;
      align-items: center;

      .copy-btn {
        display: flex;
        align-items: center;
        justify-content: center;
        background: none;
        border: none;
        padding: 3px;
        cursor: pointer;
        opacity: 0;
        transition: all 0.2s ease;
        border-radius: 4px;
        color: var(--text-muted);

        &:hover { background: var(--border-color); color: var(--text-primary); }

        .icon { width: 14px; height: 14px; }
        .copied { color: #22c55e; }
      }
    }

    &:hover .bubble-footer .copy-btn { opacity: 1; }
  }
}

@keyframes msgIn {
  from { opacity: 0; transform: translateY(8px); }
  to { opacity: 1; transform: translateY(0); }
}
</style>
