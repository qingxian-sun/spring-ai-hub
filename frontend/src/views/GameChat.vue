<template>
  <div class="game-chat" :class="{ 'dark': isDark }">
    <div class="game-wrapper">
      <!-- Start Screen -->
      <div v-if="!isGameStarted" class="start-screen">
        <div class="start-card">
          <div class="start-icon">
            <HeartIcon class="heart" />
          </div>
          <h2>哄哄模拟器</h2>
          <p class="start-desc">模拟真实场景，练习如何哄好生气的女朋友。谨慎选择你的每一句话，争取在10轮内获得她的原谅！</p>
          <div class="start-input-group">
            <textarea
              v-model="angerReason"
              placeholder="请输入女友生气的原因（选填）..."
              rows="2"
            ></textarea>
            <button class="btn-start" @click="startGame">
              <PlayIcon class="icon" />
              <span>开始游戏</span>
            </button>
          </div>
        </div>
      </div>

      <!-- Game Chat -->
      <div v-else class="game-main">
        <!-- Stats Bar -->
        <div class="stats-bar">
          <div class="stat-item forgiveness-stat">
            <div class="stat-label">
              <HeartIcon class="heart-icon" :class="{ beating: forgiveness >= 80 }" />
              <span>原谅值</span>
            </div>
            <div class="progress-track">
              <div
                class="progress-fill"
                :style="{ width: `${forgiveness}%` }"
                :class="forgivenessLevel"
              ></div>
            </div>
            <span class="stat-value" :class="forgivenessLevel">{{ forgiveness }}%</span>
          </div>
          <div class="stat-divider"></div>
          <div class="stat-item">
            <span class="stat-label-text">轮次</span>
            <span class="stat-value">{{ currentRound }}/{{ MAX_ROUNDS }}</span>
          </div>
        </div>

        <!-- Messages -->
        <div class="messages-area" ref="messagesRef">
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
              placeholder="输入你的回应..."
              rows="1"
              ref="inputRef"
              :disabled="isGameOver"
            ></textarea>
            <button
              class="btn-send"
              @click="sendMessage()"
              :disabled="isStreaming || !userInput.trim() || isGameOver"
            >
              <PaperAirplaneIcon class="icon" />
            </button>
          </div>
        </div>

        <!-- Game Over -->
        <transition name="slide-up">
          <div v-if="isGameOver" class="game-over-bar" :class="{ success: forgiveness >= 100 }">
            <span class="result-text">{{ gameResult }}</span>
            <button class="btn-restart" @click="resetGame">再来一次</button>
          </div>
        </transition>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, computed } from 'vue'
import { useDark } from '@vueuse/core'
import { PaperAirplaneIcon, HeartIcon, PlayIcon } from '@heroicons/vue/24/outline'
import ChatMessage from '../components/ChatMessage.vue'
import { chatAPI } from '../services/api'

const isDark = useDark()
const messagesRef = ref(null)
const inputRef = ref(null)
const userInput = ref('')
const isStreaming = ref(false)
const currentChatId = ref(null)
const currentMessages = ref([])
const angerReason = ref('')
const isGameStarted = ref(false)
const isGameOver = ref(false)
const gameResult = ref('')
const MAX_ROUNDS = 10
const currentRound = ref(0)
const forgiveness = ref(0)

const forgivenessLevel = computed(() => {
  if (forgiveness.value < 30) return 'low'
  if (forgiveness.value < 70) return 'medium'
  return 'high'
})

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

const startGame = async () => {
  isGameStarted.value = true
  isGameOver.value = false
  gameResult.value = ''
  currentChatId.value = Date.now().toString()
  currentMessages.value = []
  currentRound.value = 0
  forgiveness.value = 0
  const prompt = angerReason.value ? `开始游戏，女友生气原因：${angerReason.value}` : '随机生成生气原因，并开始游戏'
  await sendMessage(prompt)
}

const resetGame = () => {
  isGameStarted.value = false
  isGameOver.value = false
  gameResult.value = ''
  currentMessages.value = []
  angerReason.value = ''
  userInput.value = ''
  currentRound.value = 0
  forgiveness.value = 0
}

const sendMessage = async (content) => {
  if (isStreaming.value || (!content && !userInput.value.trim())) return
  const messageContent = content || userInput.value.trim()

  currentMessages.value.push({ role: 'user', content: messageContent, timestamp: new Date() })
  if (!content) { userInput.value = ''; adjustTextareaHeight(); currentRound.value++ }
  await scrollToBottom()

  const assistantMessage = { role: 'assistant', content: '', timestamp: new Date() }
  currentMessages.value.push(assistantMessage)
  isStreaming.value = true

  let accumulated = ''
  try {
    const reader = await chatAPI.sendGameMessage(messageContent, currentChatId.value)
    const decoder = new TextDecoder('utf-8')
    while (true) {
      const { value, done } = await reader.read()
      if (done) break
      accumulated += decoder.decode(value)

      const match = accumulated.match(/原谅值[:：]\s*(\d+)/i)
      if (match) {
        const val = parseInt(match[1])
        if (!isNaN(val)) {
          forgiveness.value = Math.min(100, Math.max(0, val))
          if (forgiveness.value >= 100) { isGameOver.value = true; gameResult.value = '恭喜你！成功哄好了女友！' }
          else if (forgiveness.value <= 0) { isGameOver.value = true; gameResult.value = '原谅值归零，女友更生气了' }
        }
      }

      const lastIdx = currentMessages.value.length - 1
      currentMessages.value.splice(lastIdx, 1, { ...assistantMessage, content: accumulated })
      await scrollToBottom()
    }

    if (currentRound.value >= MAX_ROUNDS && !isGameOver.value) {
      isGameOver.value = true
      gameResult.value = forgiveness.value >= 100
        ? '恭喜你！在最后一轮成功哄好了女友！'
        : `游戏结束：已达${MAX_ROUNDS}轮上限，当前原谅值${forgiveness.value}%，很遗憾没能完全哄好女友`
    }
  } catch (error) {
    console.error('发送失败:', error)
    currentMessages.value[currentMessages.value.length - 1] = { ...assistantMessage, content: '抱歉，发生了错误。' }
  } finally {
    isStreaming.value = false
    await scrollToBottom()
  }
}

onMounted(() => { adjustTextareaHeight() })
</script>

<style scoped lang="scss">
.game-chat {
  position: fixed;
  top: var(--navbar-height);
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  background: var(--bg-base);
  overflow: hidden;
}

.game-wrapper {
  flex: 1;
  max-width: 1000px;
  width: 100%;
  margin: 0 auto;
  padding: 1rem;
  display: flex;
  flex-direction: column;
}

.start-screen {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;

  .start-card {
    text-align: center;
    max-width: 520px;
    padding: 3rem 2.5rem;
    background: var(--bg-surface);
    border: 1px solid var(--border-color);
    border-radius: var(--radius-xl);
    box-shadow: var(--shadow-lg);

    .start-icon {
      width: 80px; height: 80px;
      display: flex; align-items: center; justify-content: center;
      margin: 0 auto 1.5rem;
      background: linear-gradient(135deg, rgba(244, 63, 94, 0.12), rgba(244, 63, 94, 0.06));
      border-radius: 50%;
      .heart { width: 40px; height: 40px; color: var(--color-rose); animation: heartbeat 1.5s ease-in-out infinite; }
    }

    h2 { font-size: 2rem; font-weight: 800; color: var(--text-primary); margin-bottom: 0.75rem; letter-spacing: -0.02em; }
    .start-desc { font-size: 0.95rem; color: var(--text-secondary); line-height: 1.7; margin-bottom: 2rem; }

    .start-input-group {
      display: flex;
      flex-direction: column;
      gap: 1rem;

      textarea {
        width: 100%;
        padding: 0.875rem 1rem;
        border: 1px solid var(--border-color);
        border-radius: var(--radius-md);
        background: var(--bg-base);
        color: var(--text-primary);
        font-family: inherit;
        font-size: 0.95rem;
        resize: none;
        line-height: 1.5;
        transition: border-color var(--transition-fast), box-shadow var(--transition-fast);
        &:focus { outline: none; border-color: var(--color-rose); box-shadow: 0 0 0 3px rgba(244, 63, 94, 0.1); }
        &::placeholder { color: var(--text-muted); }
      }

      .btn-start {
        display: flex;
        align-items: center;
        justify-content: center;
        gap: 0.5rem;
        padding: 0.85rem 2rem;
        background: linear-gradient(135deg, var(--color-rose), #e11d48);
        color: #fff;
        border: none;
        border-radius: var(--radius-md);
        font-size: 1.05rem;
        font-weight: 600;
        cursor: pointer;
        transition: all var(--transition-normal);
        &:hover { transform: translateY(-2px); box-shadow: 0 4px 16px rgba(244, 63, 94, 0.3); }
        .icon { width: 20px; height: 20px; }
      }
    }
  }
}

.game-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  background: var(--bg-surface);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  overflow: hidden;
  position: relative;
}

.stats-bar {
  display: flex;
  align-items: center;
  gap: 1.5rem;
  padding: 1rem 1.5rem;
  background: linear-gradient(135deg, rgba(244, 63, 94, 0.06), rgba(244, 63, 94, 0.02));
  border-bottom: 1px solid var(--border-light);

  .stat-item {
    display: flex;
    align-items: center;
    gap: 0.75rem;
    flex: 1;
  }

  .stat-label {
    display: flex;
    align-items: center;
    gap: 0.375rem;
    font-size: 0.875rem;
    font-weight: 500;
    color: var(--text-secondary);
    white-space: nowrap;
  }

  .heart-icon {
    width: 18px; height: 18px;
    color: var(--color-rose);
    &.beating { animation: heartbeat 0.8s ease-in-out infinite; }
  }

  .stat-label-text {
    font-size: 0.875rem;
    font-weight: 500;
    color: var(--text-secondary);
  }

  .progress-track {
    flex: 1;
    height: 8px;
    background: var(--border-color);
    border-radius: 4px;
    overflow: hidden;

    .progress-fill {
      height: 100%;
      border-radius: 4px;
      transition: width 0.5s ease;
      &.low { background: var(--color-rose); }
      &.medium { background: #f59e0b; }
      &.high { background: #22c55e; }
    }
  }

  .stat-value {
    font-size: 0.95rem;
    font-weight: 700;
    font-variant-numeric: tabular-nums;
    &.low { color: var(--color-rose); }
    &.medium { color: #f59e0b; }
    &.high { color: #22c55e; }
    &:not(.low):not(.medium):not(.high) { color: var(--text-primary); }
  }

  .stat-divider {
    width: 1px;
    height: 28px;
    background: var(--border-color);
  }
}

.messages-area {
  flex: 1;
  overflow-y: auto;
  padding: 1.5rem 2rem;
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
      border-color: var(--color-rose);
      box-shadow: 0 0 0 3px rgba(244, 63, 94, 0.08);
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
      &:disabled { opacity: 0.5; }
    }

    .btn-send {
      width: 42px; height: 42px;
      display: flex; align-items: center; justify-content: center;
      border: none; border-radius: var(--radius-sm);
      background: var(--color-rose); color: #fff;
      cursor: pointer; flex-shrink: 0;
      transition: all var(--transition-fast);
      &:hover:not(:disabled) { filter: brightness(1.1); transform: scale(1.05); }
      &:disabled { opacity: 0.4; cursor: not-allowed; }
      .icon { width: 20px; height: 20px; }
    }
  }
}

.game-over-bar {
  position: absolute;
  bottom: 1.5rem;
  left: 50%;
  transform: translateX(-50%);
  display: flex;
  align-items: center;
  gap: 1.5rem;
  padding: 1rem 1.5rem;
  background: var(--bg-elevated);
  backdrop-filter: blur(12px);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-lg);

  &.success {
    border-color: rgba(34, 197, 94, 0.3);
    background: rgba(34, 197, 94, 0.1);
  }

  .result-text {
    font-size: 0.95rem;
    font-weight: 500;
    color: var(--text-primary);
  }

  .btn-restart {
    padding: 0.5rem 1.25rem;
    background: var(--color-primary);
    color: #fff;
    border: none;
    border-radius: var(--radius-sm);
    font-size: 0.875rem;
    font-weight: 500;
    cursor: pointer;
    white-space: nowrap;
    transition: all var(--transition-fast);
    &:hover { background: var(--color-primary-hover); }
  }
}

.slide-up-enter-active, .slide-up-leave-active { transition: all 0.3s ease; }
.slide-up-enter-from, .slide-up-leave-to { opacity: 0; transform: translateX(-50%) translateY(20px); }

@keyframes heartbeat {
  0%, 100% { transform: scale(1); }
  15% { transform: scale(1.25); }
  30% { transform: scale(1); }
  45% { transform: scale(1.15); }
  60% { transform: scale(1); }
}

@media (max-width: 768px) {
  .game-wrapper { padding: 0; }
  .game-main { border-radius: 0; border: none; }
  .start-screen .start-card { padding: 2rem 1.5rem; }
  .messages-area { padding: 1rem; }
  .input-area { padding: 0.75rem 1rem; }
  .stats-bar { padding: 0.75rem 1rem; gap: 1rem; }
}
</style>
