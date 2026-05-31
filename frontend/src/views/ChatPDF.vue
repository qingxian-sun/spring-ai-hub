<template>
  <div class="chat-pdf" :class="{ 'dark': isDark }">
    <div class="pdf-layout">
      <!-- Sidebar -->
      <aside class="sidebar">
        <div class="sidebar-header">
          <router-link to="/" class="logo-link" @click="handleLogoClick">
            <DocumentTextIcon class="logo-icon" />
            <span class="logo-title">ChatPDF</span>
          </router-link>
        </div>
        <div class="history-section">
          <div class="history-header">
            <span>历史记录</span>
            <button class="btn-new" @click="startNewChat">
              <PlusIcon class="icon" />
              <span>新聊天</span>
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
              <DocumentTextIcon class="item-icon" />
              <span class="item-title">{{ chat.title || 'PDF对话' }}</span>
            </div>
            <div v-if="!chatHistory.length" class="empty-state">
              <DocumentTextIcon class="empty-icon" />
              <p>暂无记录</p>
            </div>
          </div>
        </div>
      </aside>

      <!-- Main Content -->
      <div class="main-area">
        <!-- Upload Screen -->
        <div v-if="!currentPdfName" class="upload-screen">
          <div class="upload-card">
            <div class="upload-icon-wrapper">
              <DocumentArrowUpIcon class="upload-icon" />
            </div>
            <h1>与任何 <span class="highlight">PDF</span> 对话</h1>
            <p>上传 PDF 文档，AI 将帮助你快速理解和分析文档内容</p>
            <div
              class="drop-zone"
              :class="{ dragging: isDragging, uploading: isUploading }"
              @dragover.prevent="handleDragOver"
              @dragleave.prevent="handleDragLeave"
              @drop.prevent="handleDrop"
            >
              <div v-if="isUploading" class="uploading-state">
                <div class="spinner"></div>
                <p class="status-text">正在上传文件...</p>
                <p class="filename">{{ uploadingFileName }}</p>
              </div>
              <template v-else>
                <DocumentArrowUpIcon class="drop-icon" />
                <p class="drop-text">点击上传，或将 PDF 拖拽到此处</p>
                <input
                  type="file"
                  accept=".pdf"
                  @change="handleFileUpload"
                  :disabled="isUploading"
                  class="hidden-input"
                />
                <button class="btn-upload" @click="triggerFileInput">
                  <ArrowUpTrayIcon class="icon" />
                  上传 PDF
                </button>
              </template>
            </div>
          </div>
        </div>

        <!-- Split View (PDF + Chat) -->
        <div v-else class="split-view">
          <PDFViewer :file="pdfFile" :fileName="currentPdfName" />
          <div class="chat-panel">
            <div class="messages-area" ref="messagesRef">
              <ChatMessage
                v-for="(message, index) in currentMessages"
                :key="index"
                :message="message"
                :is-stream="isStreaming && index === currentMessages.length - 1"
              />
            </div>
            <div class="input-area">
              <div class="input-row">
                <textarea
                  v-model="userInput"
                  @keydown.enter.prevent="sendMessage()"
                  placeholder="针对 PDF 内容提问..."
                  rows="1"
                  ref="inputRef"
                ></textarea>
                <button
                  class="btn-send"
                  @click="sendMessage()"
                  :disabled="isStreaming || !userInput.trim()"
                >
                  <PaperAirplaneIcon class="icon" />
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, onUnmounted } from 'vue'
import { useDark } from '@vueuse/core'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import {
  DocumentArrowUpIcon,
  DocumentTextIcon,
  PaperAirplaneIcon,
  ArrowUpTrayIcon,
  PlusIcon
} from '@heroicons/vue/24/outline'
import ChatMessage from '../components/ChatMessage.vue'
import { chatAPI } from '../services/api'
import { useRouter } from 'vue-router'
import PDFViewer from '../components/PDFViewer.vue'

const isDark = useDark()
const router = useRouter()
const messagesRef = ref(null)
const inputRef = ref(null)
const userInput = ref('')
const isStreaming = ref(false)
const isUploading = ref(false)
const currentChatId = ref(null)
const currentMessages = ref([])
const chatHistory = ref([])
const currentPdfName = ref('')
const isDragging = ref(false)
const pdfFile = ref(null)
const isDownloadingPdf = ref(false)
const uploadingFileName = ref('')
const BASE_URL = 'http://localhost:8080'

marked.setOptions({ breaks: true, gfm: true, sanitize: false })

const adjustTextareaHeight = () => {
  const el = inputRef.value
  if (!el) return
  el.style.height = 'auto'
  el.style.height = el.scrollHeight + 'px'
}

const scrollToBottom = async () => {
  await nextTick()
  if (messagesRef.value) messagesRef.value.scrollTop = messagesRef.value.scrollHeight
}

const cleanupResources = () => {
  currentPdfName.value = ''
  currentMessages.value = []
  pdfFile.value = null
  currentChatId.value = null
  isDownloadingPdf.value = false
  isUploading.value = false
  uploadingFileName.value = ''
  userInput.value = ''
  isStreaming.value = false
  if (inputRef.value) inputRef.value.style.height = 'auto'
}

const handleLogoClick = (event) => {
  event.preventDefault()
  cleanupResources()
  router.push('/')
}

const startNewChat = () => {
  cleanupResources()
  currentMessages.value = []
  currentPdfName.value = ''
  pdfFile.value = null
  currentChatId.value = null
  if (messagesRef.value) messagesRef.value.scrollTop = 0
}

const loadChat = async (chatId) => {
  if (!chatId) return
  cleanupResources()
  currentChatId.value = chatId
  try {
    const messages = await chatAPI.getChatMessages(chatId, 'pdf')
    currentMessages.value = messages.map(msg => ({ ...msg, isMarkdown: msg.role === 'assistant' }))

    isDownloadingPdf.value = true
    const response = await fetch(`${BASE_URL}/ai/pdf/file/${chatId}`)
    if (!response.ok) throw new Error('获取 PDF 失败')

    const contentDisposition = response.headers.get('content-disposition')
    let filename = 'document.pdf'
    if (contentDisposition) {
      const matches = contentDisposition.match(/filename=["']?([^"']+)["']?/)
      if (matches && matches[1]) filename = decodeURIComponent(matches[1])
    }
    currentPdfName.value = filename
    const idx = chatHistory.value.findIndex(c => c.id === chatId)
    if (idx !== -1) chatHistory.value[idx].title = filename

    const blob = await response.blob()
    pdfFile.value = new File([blob], filename, { type: 'application/pdf' })
  } catch (error) {
    console.error('加载失败:', error)
    currentMessages.value.push({ role: 'assistant', content: '加载失败，请重试。', timestamp: new Date(), isMarkdown: true })
  } finally {
    isDownloadingPdf.value = false
  }
}

const loadChatHistory = async () => {
  try {
    chatHistory.value = (await chatAPI.getChatHistory('pdf')) || []
    if (chatHistory.value.length > 0) await loadChat(chatHistory.value[0].id)
  } catch { chatHistory.value = [] }
}

const handleDrop = async (event) => {
  isDragging.value = false
  const file = event.dataTransfer.files[0]
  if (!file || file.type !== 'application/pdf') return alert('请上传 PDF 文件')
  await uploadPdf(file)
}

const handleDragOver = () => { isDragging.value = true }
const handleDragLeave = () => { isDragging.value = false }

const triggerFileInput = () => document.querySelector('.hidden-input')?.click()

const handleFileUpload = async (event) => {
  const file = event.target.files[0]
  if (!file) return
  if (file.type !== 'application/pdf') return alert('请上传 PDF 文件')
  await uploadPdf(file)
  event.target.value = ''
}

const uploadPdf = async (file) => {
  isUploading.value = true
  uploadingFileName.value = file.name
  try {
    const formData = new FormData()
    formData.append('file', file)
    const uploadChatId = currentChatId.value || `pdf_${Date.now()}`
    const response = await fetch(`${BASE_URL}/ai/pdf/upload/${uploadChatId}`, { method: 'POST', body: formData })
    if (!response.ok) throw new Error(`上传失败: ${response.status}`)
    const data = await response.json()
    currentChatId.value = data.chatId || uploadChatId
    currentPdfName.value = file.name
    pdfFile.value = file
    const newChat = {
      id: currentChatId.value,
      title: `PDF对话: ${file.name.slice(0, 20)}${file.name.length > 20 ? '...' : ''}`
    }
    if (!chatHistory.value.some(c => c.id === currentChatId.value)) {
      chatHistory.value = [newChat, ...chatHistory.value]
    }
    currentMessages.value = []
    currentMessages.value.push({
      role: 'assistant',
      content: `已上传 PDF 文件: ${file.name}。您可以开始提问了。`,
      timestamp: new Date(),
      isMarkdown: true
    })
  } catch (error) {
    console.error('上传失败:', error)
    alert('文件上传失败，请重试')
  } finally {
    isUploading.value = false
    uploadingFileName.value = ''
  }
}

const sendMessage = async () => {
  if (!userInput.value.trim() || isStreaming.value) return
  const input = userInput.value
  currentMessages.value.push({ role: 'user', content: input, timestamp: new Date() })
  userInput.value = ''
  if (inputRef.value) inputRef.value.style.height = 'auto'
  await scrollToBottom()

  const msgIdx = currentMessages.value.length
  currentMessages.value.push({ role: 'assistant', content: '', timestamp: new Date(), isMarkdown: true })

  try {
    isStreaming.value = true
    const reader = await chatAPI.sendPdfMessage(input, currentChatId.value)
    const decoder = new TextDecoder()
    let result = ''
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      result += decoder.decode(value, { stream: true })
      currentMessages.value[msgIdx] = { role: 'assistant', content: result, timestamp: new Date(), isMarkdown: true }
      await scrollToBottom()
    }
  } catch (error) {
    console.error('发送失败:', error)
    currentMessages.value[msgIdx] = { role: 'assistant', content: '发送消息失败，请重试。', timestamp: new Date(), isMarkdown: true }
  } finally {
    isStreaming.value = false
    await scrollToBottom()
  }
}

onMounted(() => { loadChatHistory(); adjustTextareaHeight() })
onUnmounted(() => { window.removeEventListener('cleanupChatPDF', cleanupResources) })
</script>

<style scoped lang="scss">
.chat-pdf {
  position: fixed;
  top: var(--navbar-height);
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  background: var(--bg-base);
  overflow: hidden;
}

.pdf-layout {
  flex: 1;
  display: flex;
  max-width: 1800px;
  width: 100%;
  margin: 0 auto;
  padding: 1rem;
  gap: 1rem;
  height: 100%;
}

.sidebar {
  width: 280px;
  background: var(--bg-surface);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  display: flex;
  flex-direction: column;
  overflow: hidden;
  flex-shrink: 0;

  .sidebar-header {
    padding: 1.25rem;
    border-bottom: 1px solid var(--border-light);

    .logo-link {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      text-decoration: none;
      color: inherit;
      &:hover { opacity: 0.8; }

      .logo-icon { width: 24px; height: 24px; color: var(--color-purple); }
      .logo-title {
        font-size: 1.3rem;
        font-weight: 800;
        background: linear-gradient(135deg, var(--color-purple) 0%, #c026d3 100%);
        -webkit-background-clip: text;
        -webkit-text-fill-color: transparent;
        background-clip: text;
      }
    }
  }

  .history-section {
    flex: 1;
    overflow-y: auto;
    padding: 0.5rem;

    .history-header {
      padding: 0.5rem 0.75rem 0.75rem;
      display: flex;
      align-items: center;
      justify-content: space-between;

      span {
        font-size: 0.75rem;
        font-weight: 600;
        color: var(--text-muted);
        text-transform: uppercase;
        letter-spacing: 0.05em;
      }

      .btn-new {
        display: flex;
        align-items: center;
        gap: 0.25rem;
        padding: 0.35rem 0.65rem;
        border: none;
        border-radius: var(--radius-sm);
        background: var(--color-purple);
        color: #fff;
        font-size: 0.75rem;
        cursor: pointer;
        transition: all var(--transition-fast);
        &:hover { filter: brightness(1.1); transform: translateY(-1px); }
        .icon { width: 14px; height: 14px; }
      }
    }

    .history-item {
      display: flex;
      align-items: center;
      gap: 0.625rem;
      padding: 0.65rem 0.875rem;
      border-radius: var(--radius-sm);
      cursor: pointer;
      transition: all var(--transition-fast);
      margin-bottom: 2px;

      &:hover { background: rgba(139, 92, 246, 0.06); }
      &.active {
        background: rgba(139, 92, 246, 0.1);
        .item-icon, .item-title { color: var(--color-purple); }
      }
      .item-icon { width: 18px; height: 18px; color: var(--text-muted); flex-shrink: 0; }
      .item-title { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 0.875rem; color: var(--text-secondary); }
    }

    .empty-state {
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

.main-area {
  flex: 1;
  display: flex;
  flex-direction: column;
  background: var(--bg-surface);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  overflow: hidden;
  min-width: 0;
}

.upload-screen {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 2rem;

  .upload-card {
    text-align: center;
    max-width: 600px;
    width: 100%;

    .upload-icon-wrapper {
      width: 80px; height: 80px;
      display: flex; align-items: center; justify-content: center;
      margin: 0 auto 1.5rem;
      background: rgba(139, 92, 246, 0.08);
      border-radius: 50%;
      .upload-icon { width: 40px; height: 40px; color: var(--color-purple); }
    }

    h1 { font-size: 2.5rem; font-weight: 800; margin-bottom: 0.75rem; color: var(--text-primary); letter-spacing: -0.02em;
      .highlight {
        background: linear-gradient(135deg, var(--color-purple) 0%, #c026d3 100%);
        -webkit-background-clip: text; -webkit-text-fill-color: transparent; background-clip: text;
      }
    }
    p { font-size: 1.05rem; color: var(--text-secondary); margin-bottom: 2.5rem; }

    .drop-zone {
      border: 2px dashed var(--border-color);
      border-radius: var(--radius-xl);
      padding: 3rem 2rem;
      background: var(--bg-base);
      transition: all var(--transition-normal);
      cursor: pointer;

      &.dragging {
        border-color: var(--color-purple);
        background: rgba(139, 92, 246, 0.04);
      }
      &.uploading { border-color: var(--color-primary); background: rgba(99, 102, 241, 0.04); }

      .uploading-state {
        .spinner {
          width: 40px; height: 40px;
          border: 3px solid var(--border-color);
          border-left-color: var(--color-primary);
          border-radius: 50%;
          margin: 0 auto 1rem;
          animation: spin 0.8s linear infinite;
        }
        .status-text { font-size: 1.1rem; font-weight: 500; color: var(--color-primary); margin-bottom: 0.25rem; }
        .filename { font-size: 0.85rem; color: var(--text-muted); }
      }

      .drop-icon { width: 48px; height: 48px; color: var(--text-muted); margin-bottom: 1rem; }
      .drop-text { font-size: 1.1rem; color: var(--text-secondary); margin-bottom: 1.5rem; }
      .hidden-input { display: none; }

      .btn-upload {
        display: inline-flex;
        align-items: center;
        gap: 0.5rem;
        padding: 0.7rem 1.75rem;
        background: var(--color-purple);
        color: #fff;
        border: none;
        border-radius: var(--radius-md);
        font-size: 0.95rem;
        font-weight: 500;
        cursor: pointer;
        transition: all var(--transition-normal);
        &:hover { filter: brightness(1.1); transform: translateY(-1px); box-shadow: 0 4px 12px rgba(139, 92, 246, 0.3); }
        .icon { width: 18px; height: 18px; }
      }
    }
  }
}

.split-view {
  flex: 1;
  display: flex;
  overflow: hidden;
}

.chat-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;

  .messages-area {
    flex: 1;
    overflow-y: auto;
    padding: 1.5rem;
  }

  .input-area {
    flex-shrink: 0;
    padding: 1rem 1.5rem;
    border-top: 1px solid var(--border-light);

    .input-row {
      display: flex;
      gap: 0.5rem;
      align-items: flex-end;
      padding: 0.5rem;
      background: var(--bg-base);
      border: 1px solid var(--border-color);
      border-radius: var(--radius-lg);
      transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
      &:focus-within {
        border-color: var(--color-purple);
        box-shadow: 0 0 0 3px rgba(139, 92, 246, 0.08);
      }

      textarea {
        flex: 1;
        resize: none;
        border: none;
        background: transparent;
        padding: 0.625rem 0.5rem;
        color: var(--text-primary);
        font-family: inherit;
        font-size: 0.95rem;
        line-height: 1.5;
        max-height: 150px;
        &:focus { outline: none; }
        &::placeholder { color: var(--text-muted); }
      }

      .btn-send {
        width: 42px; height: 42px;
        display: flex; align-items: center; justify-content: center;
        border: none; border-radius: var(--radius-sm);
        background: var(--color-purple); color: #fff;
        cursor: pointer; flex-shrink: 0;
        transition: all var(--transition-fast);
        &:hover:not(:disabled) { filter: brightness(1.1); transform: scale(1.05); }
        &:disabled { opacity: 0.4; cursor: not-allowed; }
        .icon { width: 20px; height: 20px; }
      }
    }
  }
}

@keyframes spin {
  to { transform: rotate(360deg); }
}

@media (max-width: 1024px) {
  .split-view { flex-direction: column; }
}

@media (max-width: 768px) {
  .pdf-layout { padding: 0; }
  .sidebar { display: none; }
  .main-area { border-radius: 0; border: none; }
  .upload-screen { padding: 1.5rem; }
  .upload-screen .upload-card h1 { font-size: 1.75rem; }
}
</style>
