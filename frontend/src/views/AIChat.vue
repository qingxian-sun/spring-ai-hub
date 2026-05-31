<template>
  <div class="ai-chat" :class="{ 'dark': isDark }">
    <div class="chat-layout">
      <!-- Sidebar -->
      <aside class="sidebar" :class="{ collapsed: sidebarCollapsed }">
        <div class="sidebar-header">
          <h2 class="sidebar-title">聊天记录</h2>
          <button class="btn-new-chat" @click="startNewChat">
            <PlusIcon class="icon" />
            <span>新对话</span>
          </button>
        </div>
        <div class="history-list">
          <div
            v-for="chat in chatHistory"
            :key="chat.id"
            class="history-item"
            :class="{ active: currentChatId === chat.id }"
            @click="loadChat(chat.id)"
          >
            <ChatBubbleLeftRightIcon class="item-icon" />
            <span class="item-title">{{ chat.title || '新对话' }}</span>
          </div>
          <div v-if="!chatHistory.length" class="empty-history">
            <ChatBubbleLeftRightIcon class="empty-icon" />
            <p>暂无聊天记录</p>
          </div>
        </div>
      </aside>

      <!-- Main Chat Area -->
      <div class="chat-main">
        <!-- Messages -->
        <div class="messages-area" ref="messagesRef">
          <div v-if="!currentMessages.length" class="empty-chat">
            <div class="empty-icon-wrapper">
              <SparklesIcon class="empty-icon" />
            </div>
            <h2>开始 AI 对话</h2>
            <p>输入消息，或上传图片、音频、视频文件</p>
            <div class="quick-prompts">
              <button v-for="prompt in quickPrompts" :key="prompt" class="prompt-chip" @click="userInput = prompt">
                {{ prompt }}
              </button>
            </div>
          </div>
          <ChatMessage
            v-for="(message, index) in currentMessages"
            :key="index"
            :message="message"
            :is-stream="isStreaming && index === currentMessages.length - 1"
          />
        </div>

        <!-- Input Area -->
        <div class="input-area">
          <div v-if="selectedFiles.length > 0" class="file-preview-bar">
            <div v-for="(file, index) in selectedFiles" :key="index" class="file-chip">
              <DocumentIcon class="chip-icon" />
              <span class="chip-name">{{ file.name }}</span>
              <span class="chip-size">{{ formatFileSize(file.size) }}</span>
              <button class="chip-remove" @click="removeFile(index)">
                <XMarkIcon class="remove-icon" />
              </button>
            </div>
          </div>

          <div class="input-row">
            <input
              type="file"
              ref="fileInput"
              @change="handleFileUpload"
              accept="image/*,audio/*,video/*"
              multiple
              class="hidden-input"
            />
            <button
              class="btn-attach"
              @click="triggerFileInput"
              :disabled="isStreaming"
              title="上传文件"
            >
              <PaperClipIcon class="btn-icon" />
            </button>
            <textarea
              v-model="userInput"
              @keydown.enter.prevent="sendMessage"
              :placeholder="placeholderText"
              rows="1"
              ref="inputRef"
              class="chat-input"
            ></textarea>
            <button
              class="btn-send"
              @click="sendMessage"
              :disabled="isStreaming || (!userInput.trim() && !selectedFiles.length)"
              title="发送"
            >
              <PaperAirplaneIcon class="btn-icon" />
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, computed } from 'vue'
import { useDark } from '@vueuse/core'
import {
  ChatBubbleLeftRightIcon,
  PaperAirplaneIcon,
  PlusIcon,
  PaperClipIcon,
  DocumentIcon,
  XMarkIcon,
  SparklesIcon
} from '@heroicons/vue/24/outline'
import ChatMessage from '../components/ChatMessage.vue'
import { chatAPI } from '../services/api'

const isDark = useDark()
const messagesRef = ref(null)
const inputRef = ref(null)
const userInput = ref('')
const isStreaming = ref(false)
const currentChatId = ref(null)
const currentMessages = ref([])
const chatHistory = ref([])
const fileInput = ref(null)
const selectedFiles = ref([])
const sidebarCollapsed = ref(false)

const quickPrompts = ['帮我写一首诗', '解释一下量子计算', '写一段 Python 代码']

const placeholderText = computed(() => {
  if (selectedFiles.value.length > 0) {
    const type = selectedFiles.value[0].type.split('/')[0]
    const labels = { image: '图片', audio: '音频', video: '视频' }
    return `已选择 ${selectedFiles.value.length} 个${labels[type] || '文件'}，输入消息...`
  }
  return '输入消息，可以上传图片、音频或视频...'
})

const FILE_LIMITS = {
  image: { maxSize: 10 * 1024 * 1024, maxFiles: 3, description: '图片文件' },
  audio: { maxSize: 10 * 1024 * 1024, maxDuration: 180, maxFiles: 3, description: '音频文件' },
  video: { maxSize: 150 * 1024 * 1024, maxDuration: 40, maxFiles: 3, description: '视频文件' }
}

const adjustTextareaHeight = () => {
  const el = inputRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = Math.min(el.scrollHeight, 150) + 'px'
}

const scrollToBottom = async () => {
  await nextTick()
  if (messagesRef.value) {
    messagesRef.value.scrollTop = messagesRef.value.scrollHeight
  }
}

const triggerFileInput = () => fileInput.value?.click()

const validateFile = async (file) => {
  const type = file.type.split('/')[0]
  const limit = FILE_LIMITS[type]
  if (!limit) return { valid: false, error: '不支持的文件类型' }
  if (file.size > limit.maxSize) return { valid: false, error: `文件大小不能超过${limit.maxSize / 1024 / 1024}MB` }
  if ((type === 'audio' || type === 'video') && limit.maxDuration) {
    try {
      const duration = await getMediaDuration(file)
      if (duration > limit.maxDuration) {
        return { valid: false, error: `${type === 'audio' ? '音频' : '视频'}时长不能超过${limit.maxDuration}秒` }
      }
    } catch {
      return { valid: false, error: '无法读取媒体文件时长' }
    }
  }
  return { valid: true }
}

const getMediaDuration = (file) => {
  return new Promise((resolve, reject) => {
    const el = file.type.startsWith('audio/') ? new Audio() : document.createElement('video')
    el.preload = 'metadata'
    el.onloadedmetadata = () => { resolve(el.duration); URL.revokeObjectURL(el.src) }
    el.onerror = () => { reject(new Error()); URL.revokeObjectURL(el.src) }
    el.src = URL.createObjectURL(file)
  })
}

const handleFileUpload = async (event) => {
  const files = Array.from(event.target.files || [])
  if (!files.length) return
  const firstType = files[0].type.split('/')[0]
  if (files.some(f => f.type.split('/')[0] !== firstType)) {
    alert('请选择相同类型的文件')
    event.target.value = ''
    return
  }
  for (const file of files) {
    const { valid, error } = await validateFile(file)
    if (!valid) { alert(error); event.target.value = ''; return }
  }
  selectedFiles.value = files
}

const formatFileSize = (bytes) => {
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / (1024 * 1024)).toFixed(1) + ' MB'
}

const removeFile = (index) => {
  selectedFiles.value = selectedFiles.value.filter((_, i) => i !== index)
  if (!selectedFiles.value.length) fileInput.value.value = ''
}

const sendMessage = async () => {
  if (isStreaming.value || (!userInput.value.trim() && !selectedFiles.value.length)) return

  currentMessages.value.push({ role: 'user', content: userInput.value.trim(), timestamp: new Date() })
  userInput.value = ''
  adjustTextareaHeight()
  await scrollToBottom()

  const formData = new FormData()
  if (currentMessages.value[currentMessages.value.length - 1].content) {
    formData.append('prompt', currentMessages.value[currentMessages.value.length - 1].content)
  }
  selectedFiles.value.forEach(f => formData.append('files', f))

  const assistantMessage = { role: 'assistant', content: '', timestamp: new Date() }
  currentMessages.value.push(assistantMessage)
  isStreaming.value = true

  try {
    const reader = await chatAPI.sendMessage(formData, currentChatId.value)
    const decoder = new TextDecoder('utf-8')
    let accumulated = ''
    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      accumulated += decoder.decode(value)
      currentMessages.value[currentMessages.value.length - 1] = { ...assistantMessage, content: accumulated }
      await scrollToBottom()
    }
  } catch (error) {
    console.error('发送失败:', error)
    currentMessages.value[currentMessages.value.length - 1] = { ...assistantMessage, content: '抱歉，发生了错误，请稍后重试。' }
  } finally {
    isStreaming.value = false
    selectedFiles.value = []
    fileInput.value.value = ''
    await scrollToBottom()
  }
}

const loadChat = async (chatId) => {
  currentChatId.value = chatId
  try {
    currentMessages.value = await chatAPI.getChatMessages(chatId, 'chat')
  } catch (error) {
    console.error('加载失败:', error)
    currentMessages.value = []
  }
}

const loadChatHistory = async () => {
  try {
    chatHistory.value = (await chatAPI.getChatHistory('chat')) || []
    if (chatHistory.value.length > 0) {
      await loadChat(chatHistory.value[0].id)
    } else {
      startNewChat()
    }
  } catch {
    chatHistory.value = []
    startNewChat()
  }
}

const startNewChat = () => {
  const id = Date.now().toString()
  currentChatId.value = id
  currentMessages.value = []
  chatHistory.value = [{ id, title: `对话 ${id.slice(-6)}` }, ...chatHistory.value]
}

onMounted(() => {
  loadChatHistory()
  adjustTextareaHeight()
})
</script>

<style scoped lang="scss">
.ai-chat {
  position: fixed;
  top: var(--navbar-height);
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  background: var(--bg-base);
  overflow: hidden;
}

.chat-layout {
  flex: 1;
  display: flex;
  max-width: 1500px;
  width: 100%;
  margin: 0 auto;
  padding: 1rem;
  gap: 1rem;
  height: 100%;
}

// Sidebar
.sidebar {
  width: 280px;
  display: flex;
  flex-direction: column;
  background: var(--bg-surface);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  overflow: hidden;
  flex-shrink: 0;

  .sidebar-header {
    flex-shrink: 0;
    padding: 1.25rem;
    display: flex;
    align-items: center;
    justify-content: space-between;
    border-bottom: 1px solid var(--border-light);

    .sidebar-title {
      font-size: 1rem;
      font-weight: 600;
      color: var(--text-primary);
    }

    .btn-new-chat {
      display: flex;
      align-items: center;
      gap: 0.375rem;
      padding: 0.4rem 0.75rem;
      border-radius: var(--radius-sm);
      background: var(--color-primary);
      color: #fff;
      border: none;
      font-size: 0.8rem;
      font-weight: 500;
      cursor: pointer;
      transition: all var(--transition-fast);

      &:hover {
        background: var(--color-primary-hover);
        transform: translateY(-1px);
      }

      .icon { width: 16px; height: 16px; }
    }
  }

  .history-list {
    flex: 1;
    overflow-y: auto;
    padding: 0.5rem;

    .history-item {
      display: flex;
      align-items: center;
      gap: 0.625rem;
      padding: 0.7rem 0.875rem;
      border-radius: var(--radius-sm);
      cursor: pointer;
      transition: all var(--transition-fast);
      margin-bottom: 2px;

      &:hover { background: var(--color-primary-light); }
      &.active { background: var(--color-primary-light); }

      .item-icon {
        width: 18px;
        height: 18px;
        color: var(--text-muted);
        flex-shrink: 0;
      }

      .item-title {
        flex: 1;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
        font-size: 0.875rem;
        color: var(--text-secondary);
      }

      &.active {
        .item-icon, .item-title { color: var(--color-primary); }
      }
    }

    .empty-history {
      display: flex;
      flex-direction: column;
      align-items: center;
      padding: 2rem 1rem;
      color: var(--text-muted);
      gap: 0.5rem;

      .empty-icon { width: 32px; height: 32px; }
      p { font-size: 0.85rem; }
    }
  }
}

// Main Chat
.chat-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  background: var(--bg-surface);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  overflow: hidden;
  min-width: 0;
}

.messages-area {
  flex: 1;
  overflow-y: auto;
  padding: 1.5rem 2rem;

  .empty-chat {
    height: 100%;
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 0.75rem;
    color: var(--text-secondary);

    .empty-icon-wrapper {
      width: 72px;
      height: 72px;
      display: flex;
      align-items: center;
      justify-content: center;
      border-radius: 50%;
      background: var(--color-primary-light);
      margin-bottom: 0.5rem;

      .empty-icon { width: 36px; height: 36px; color: var(--color-primary); }
    }

    h2 { font-size: 1.5rem; font-weight: 700; color: var(--text-primary); }
    p { font-size: 0.95rem; }

    .quick-prompts {
      display: flex;
      gap: 0.5rem;
      margin-top: 0.75rem;
      flex-wrap: wrap;
      justify-content: center;

      .prompt-chip {
        padding: 0.5rem 1rem;
        border-radius: 9999px;
        background: var(--bg-base);
        border: 1px solid var(--border-color);
        color: var(--text-secondary);
        font-size: 0.85rem;
        cursor: pointer;
        transition: all var(--transition-fast);

        &:hover {
          border-color: var(--color-primary);
          color: var(--color-primary);
          background: var(--color-primary-light);
        }
      }
    }
  }
}

// Input
.input-area {
  flex-shrink: 0;
  padding: 1rem 1.5rem;
  border-top: 1px solid var(--border-light);

  .file-preview-bar {
    display: flex;
    flex-wrap: wrap;
    gap: 0.5rem;
    margin-bottom: 0.75rem;

    .file-chip {
      display: flex;
      align-items: center;
      gap: 0.375rem;
      padding: 0.375rem 0.625rem;
      background: var(--color-primary-light);
      border-radius: var(--radius-sm);
      font-size: 0.8rem;

      .chip-icon { width: 16px; height: 16px; color: var(--color-primary); }
      .chip-name { color: var(--text-primary); max-width: 150px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
      .chip-size { color: var(--text-muted); font-size: 0.75rem; }
      .chip-remove {
        display: flex;
        align-items: center;
        justify-content: center;
        border: none;
        background: none;
        cursor: pointer;
        padding: 2px;
        border-radius: 4px;
        color: var(--text-muted);
        transition: all var(--transition-fast);
        &:hover { background: var(--color-rose); color: #fff; }
        .remove-icon { width: 14px; height: 14px; }
      }
    }
  }

  .input-row {
    display: flex;
    gap: 0.5rem;
    align-items: flex-end;
    padding: 0.625rem;
    background: var(--bg-base);
    border: 1px solid var(--border-color);
    border-radius: var(--radius-lg);
    transition: border-color var(--transition-fast), box-shadow var(--transition-fast);

    &:focus-within {
      border-color: var(--color-primary);
      box-shadow: 0 0 0 3px var(--color-primary-light);
    }

    .hidden-input { display: none; }

    .btn-attach,
    .btn-send {
      width: 40px;
      height: 40px;
      display: flex;
      align-items: center;
      justify-content: center;
      border: none;
      border-radius: var(--radius-sm);
      cursor: pointer;
      transition: all var(--transition-fast);
      flex-shrink: 0;

      .btn-icon { width: 20px; height: 20px; }

      &:disabled {
        opacity: 0.4;
        cursor: not-allowed;
      }
    }

    .btn-attach {
      background: var(--color-primary-light);
      color: var(--color-primary);
      &:hover:not(:disabled) { background: var(--color-primary); color: #fff; }
    }

    .btn-send {
      background: var(--color-primary);
      color: #fff;
      &:hover:not(:disabled) {
        background: var(--color-primary-hover);
        transform: scale(1.05);
      }
    }

    .chat-input {
      flex: 1;
      resize: none;
      border: none;
      background: transparent;
      padding: 0.625rem 0.25rem;
      color: var(--text-primary);
      font-family: inherit;
      font-size: 0.95rem;
      line-height: 1.5;
      max-height: 150px;
      min-height: 24px;

      &:focus { outline: none; }
      &::placeholder { color: var(--text-muted); }
    }
  }
}

@media (max-width: 768px) {
  .chat-layout { padding: 0; }
  .sidebar { display: none; }
  .chat-main { border-radius: 0; border: none; }
  .messages-area { padding: 1rem; }
  .input-area { padding: 0.75rem 1rem; }
}
</style>
