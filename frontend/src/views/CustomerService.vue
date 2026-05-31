<template>
  <div class="customer-service" :class="{ 'dark': isDark }">
    <div class="chat-layout">
      <!-- Sidebar -->
      <aside class="sidebar">
        <div class="sidebar-header">
          <h2>咨询记录</h2>
          <button class="btn-new" @click="startNewChat">
            <PlusIcon class="icon" />
            <span>新咨询</span>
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
            <span class="item-title">{{ chat.title || '新咨询' }}</span>
          </div>
          <div v-if="!chatHistory.length" class="empty-state">
            <ChatBubbleLeftRightIcon class="empty-icon" />
            <p>暂无咨询记录</p>
          </div>
        </div>
      </aside>

      <!-- Main Chat -->
      <div class="chat-main">
        <!-- Service Header -->
        <div class="chat-header">
          <div class="agent-info">
            <div class="agent-avatar">
              <ComputerDesktopIcon class="avatar-icon" />
            </div>
            <div class="agent-detail">
              <h3>小黑</h3>
              <div class="status-badge">
                <span class="status-dot"></span>
                <span>在线 · 黑马程序员智能客服</span>
              </div>
            </div>
          </div>
        </div>

        <!-- Messages -->
        <div class="messages-area" ref="messagesRef">
          <div v-if="!currentMessages.length" class="empty-chat">
            <div class="empty-icon-wrap">
              <UserGroupIcon class="empty-icon" />
            </div>
            <h2>黑马智能客服</h2>
            <p>有什么可以帮您的？</p>
          </div>
          <ChatMessage
            v-for="(message, index) in currentMessages"
            :key="index"
            :message="message"
            :is-stream="isStreaming && index === currentMessages.length - 1"
          />
        </div>

        <!-- Input -->
        <div class="input-area">
          <div class="input-row">
            <textarea
              v-model="userInput"
              @keydown.enter.prevent="sendMessage()"
              placeholder="请输入您的问题..."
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

    <!-- Booking Modal -->
    <Teleport to="body">
      <transition name="modal">
        <div v-if="showBookingModal" class="modal-overlay" @click.self="showBookingModal = false">
          <div class="modal-content">
            <div class="modal-icon">
              <CheckBadgeIcon class="check-icon" />
            </div>
            <h3>预约成功</h3>
            <div class="booking-info" v-html="bookingInfo"></div>
            <button class="btn-confirm" @click="showBookingModal = false">知道了</button>
          </div>
        </div>
      </transition>
    </Teleport>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { useDark } from '@vueuse/core'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import {
  ChatBubbleLeftRightIcon,
  PaperAirplaneIcon,
  PlusIcon,
  ComputerDesktopIcon,
  UserGroupIcon,
  CheckBadgeIcon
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
const showBookingModal = ref(false)
const bookingInfo = ref('')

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

const sendMessage = async (content) => {
  if (isStreaming.value || (!content && !userInput.value.trim())) return
  const messageContent = content || userInput.value.trim()

  currentMessages.value.push({ role: 'user', content: messageContent, timestamp: new Date() })
  if (!content) { userInput.value = ''; adjustTextareaHeight() }
  await scrollToBottom()

  const assistantMessage = { role: 'assistant', content: '', timestamp: new Date(), isMarkdown: true }
  currentMessages.value.push(assistantMessage)
  isStreaming.value = true

  let accumulated = ''
  try {
    const reader = await chatAPI.sendServiceMessage(messageContent, currentChatId.value)
    const decoder = new TextDecoder('utf-8')
    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      accumulated += decoder.decode(value)
      const lastIdx = currentMessages.value.length - 1
      currentMessages.value.splice(lastIdx, 1, { ...assistantMessage, content: accumulated })
      await scrollToBottom()
    }
    if (accumulated.includes('预约编号')) {
      const match = accumulated.match(/【(.*?)】/s)
      if (match) {
        bookingInfo.value = DOMPurify.sanitize(marked.parse(match[1]), {
          ADD_TAGS: ['code', 'pre', 'span'],
          ADD_ATTR: ['class', 'language']
        })
        showBookingModal.value = true
      }
    }
  } catch (error) {
    console.error('发送失败:', error)
    currentMessages.value[currentMessages.value.length - 1] = { ...assistantMessage, content: '抱歉，发生了错误，请稍后重试。' }
  } finally {
    isStreaming.value = false
    await scrollToBottom()
  }
}

const loadChat = async (chatId) => {
  currentChatId.value = chatId
  try {
    currentMessages.value = (await chatAPI.getChatMessages(chatId, 'service')).map(msg => ({
      ...msg,
      isMarkdown: msg.role === 'assistant'
    }))
  } catch { currentMessages.value = [] }
}

const loadChatHistory = async () => {
  try {
    chatHistory.value = (await chatAPI.getChatHistory('service')) || []
    if (chatHistory.value.length > 0) await loadChat(chatHistory.value[0].id)
    else await startNewChat()
  } catch { chatHistory.value = []; await startNewChat() }
}

const startNewChat = async () => {
  const id = Date.now().toString()
  currentChatId.value = id
  currentMessages.value = []
  chatHistory.value = [{ id, title: `咨询 ${id.slice(-6)}` }, ...chatHistory.value]
  await sendMessage('你好')
}

onMounted(() => { loadChatHistory(); adjustTextareaHeight() })
</script>

<style scoped lang="scss">
.customer-service {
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

    h2 { font-size: 1rem; font-weight: 600; color: var(--text-primary); }

    .btn-new {
      display: flex;
      align-items: center;
      gap: 0.375rem;
      padding: 0.4rem 0.75rem;
      border-radius: var(--radius-sm);
      background: var(--color-cyan);
      color: #fff;
      border: none;
      font-size: 0.8rem;
      font-weight: 500;
      cursor: pointer;
      transition: all var(--transition-fast);
      &:hover { filter: brightness(1.1); transform: translateY(-1px); }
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
      &.active {
        background: rgba(6, 182, 212, 0.08);
        .item-icon, .item-title { color: var(--color-cyan); }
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

.chat-header {
  flex-shrink: 0;
  padding: 1rem 1.5rem;
  border-bottom: 1px solid var(--border-light);
  background: var(--bg-surface);

  .agent-info {
    display: flex;
    align-items: center;
    gap: 0.875rem;

    .agent-avatar {
      width: 44px;
      height: 44px;
      display: flex;
      align-items: center;
      justify-content: center;
      background: linear-gradient(135deg, var(--color-cyan), #0891b2);
      border-radius: var(--radius-sm);
      .avatar-icon { width: 24px; height: 24px; color: #fff; }
    }

    .agent-detail {
      h3 { font-size: 1.05rem; font-weight: 600; color: var(--text-primary); }
      .status-badge {
        display: flex;
        align-items: center;
        gap: 0.375rem;
        font-size: 0.8rem;
        color: var(--text-secondary);
        .status-dot {
          width: 7px;
          height: 7px;
          border-radius: 50%;
          background: #22c55e;
          animation: pulse-dot 2s ease-in-out infinite;
        }
      }
    }
  }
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
    gap: 0.5rem;
    color: var(--text-secondary);
    .empty-icon-wrap {
      width: 72px; height: 72px;
      display: flex; align-items: center; justify-content: center;
      border-radius: 50%;
      background: rgba(6, 182, 212, 0.08);
      margin-bottom: 0.5rem;
      .empty-icon { width: 36px; height: 36px; color: var(--color-cyan); }
    }
    h2 { font-size: 1.5rem; font-weight: 700; color: var(--text-primary); }
    p { font-size: 0.95rem; }
  }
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
      border-color: var(--color-cyan);
      box-shadow: 0 0 0 3px rgba(6, 182, 212, 0.1);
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
      background: var(--color-cyan); color: #fff;
      cursor: pointer; flex-shrink: 0;
      transition: all var(--transition-fast);
      &:hover:not(:disabled) { filter: brightness(1.1); transform: scale(1.05); }
      &:disabled { opacity: 0.4; cursor: not-allowed; }
      .icon { width: 20px; height: 20px; }
    }
  }
}

// Modal
.modal-overlay {
  position: fixed;
  inset: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
  backdrop-filter: blur(4px);
}

.modal-content {
  background: var(--bg-surface);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-xl);
  padding: 2.5rem 2rem 2rem;
  max-width: 480px;
  width: 90%;
  text-align: center;
  box-shadow: var(--shadow-xl);

  .modal-icon {
    width: 64px; height: 64px;
    display: flex; align-items: center; justify-content: center;
    margin: 0 auto 1rem;
    background: rgba(34, 197, 94, 0.1);
    border-radius: 50%;
    .check-icon { width: 36px; height: 36px; color: #22c55e; }
  }

  h3 { font-size: 1.35rem; font-weight: 700; color: var(--text-primary); margin-bottom: 0.75rem; }
  .booking-info { margin: 1rem 0 1.5rem; text-align: left; line-height: 1.7; color: var(--text-secondary); font-size: 0.9rem; }

  .btn-confirm {
    padding: 0.7rem 2.5rem;
    background: var(--color-cyan); color: #fff;
    border: none; border-radius: var(--radius-sm);
    font-size: 0.95rem; font-weight: 500; cursor: pointer;
    transition: all var(--transition-fast);
    &:hover { filter: brightness(1.1); }
  }
}

// Modal transitions
.modal-enter-active, .modal-leave-active { transition: all 0.3s ease; }
.modal-enter-from, .modal-leave-to { opacity: 0; }
.modal-enter-from .modal-content, .modal-leave-to .modal-content { transform: scale(0.9) translateY(20px); }

@keyframes pulse-dot {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.5; }
}

@media (max-width: 768px) {
  .chat-layout { padding: 0; }
  .sidebar { display: none; }
  .chat-main { border-radius: 0; border: none; }
  .messages-area { padding: 1rem; }
  .input-area { padding: 0.75rem 1rem; }
}
</style>
