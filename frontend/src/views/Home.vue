<template>
  <div class="home" :class="{ 'dark': isDark }">
    <!-- Hero Section -->
    <section class="hero">
      <div class="hero-bg">
        <div class="gradient-orb orb-1"></div>
        <div class="gradient-orb orb-2"></div>
        <div class="gradient-orb orb-3"></div>
      </div>
      <div class="hero-content">
        <div class="hero-badge">
          <SparklesIcon class="badge-icon" />
          <span>AI 智能服务平台</span>
        </div>
        <h1 class="hero-title">
          探索
          <span class="gradient-text"> AI </span>
          的无限可能
        </h1>
        <p class="hero-subtitle">
          集成多模态对话、智能客服、知识库问答等前沿 AI 能力，为您提供全方位的智能服务体验
        </p>
      </div>
    </section>

    <!-- Cards Section -->
    <section class="apps-section">
      <div class="section-header">
        <h2 class="section-title">选择您的 AI 助手</h2>
        <p class="section-desc">点击卡片，即刻体验</p>
      </div>
      <div class="cards-grid">
        <router-link
          v-for="app in aiApps"
          :key="app.id"
          :to="app.route"
          class="app-card"
          :style="{ '--card-accent': app.color }"
        >
          <div class="card-glow"></div>
          <div class="card-icon-wrapper">
            <component :is="app.icon" class="card-icon" />
          </div>
          <div class="card-body">
            <h3 class="card-title">{{ app.title }}</h3>
            <p class="card-desc">{{ app.description }}</p>
          </div>
          <div class="card-footer">
            <span class="card-action">开始使用</span>
            <ArrowRightIcon class="arrow-icon" />
          </div>
          <div class="card-shine"></div>
        </router-link>
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useDark } from '@vueuse/core'
import {
  ChatBubbleLeftRightIcon,
  HeartIcon,
  UserGroupIcon,
  DocumentTextIcon,
  ArrowRightIcon,
  SparklesIcon
} from '@heroicons/vue/24/outline'

const isDark = useDark()

const aiApps = ref([
  {
    id: 1,
    title: 'AI 聊天',
    description: '多模态对话机器人，支持图片、音频、视频输入，提供智能流畅的对话体验',
    route: '/ai-chat',
    icon: ChatBubbleLeftRightIcon,
    color: '#6366f1'
  },
  {
    id: 2,
    title: '哄哄模拟器',
    description: '模拟真实情感场景，帮你练习沟通技巧，成为更好的另一半',
    route: '/game',
    icon: HeartIcon,
    color: '#f43f5e'
  },
  {
    id: 3,
    title: '黑马智能客服',
    description: '7×24 小时在线，秒级响应，为你解答课程咨询与学习疑问',
    route: '/customer-service',
    icon: UserGroupIcon,
    color: '#06b6d4'
  },
  {
    id: 4,
    title: 'ChatPDF',
    description: '上传 PDF 文档，构建个人知识库，让 AI 帮你深度理解文档内容',
    route: '/chat-pdf',
    icon: DocumentTextIcon,
    color: '#8b5cf6'
  }
])
</script>

<style scoped lang="scss">
.home {
  flex: 1;
  background: var(--bg-base);
  transition: background-color var(--transition-normal);
}

// ========== Hero Section ==========
.hero {
  position: relative;
  padding: 5rem 2rem 4rem;
  text-align: center;
  overflow: hidden;

  .hero-bg {
    position: absolute;
    inset: 0;
    pointer-events: none;

    .gradient-orb {
      position: absolute;
      border-radius: 50%;
      filter: blur(80px);
      opacity: 0.12;
      animation: float 20s ease-in-out infinite;
    }

    .orb-1 {
      width: 500px;
      height: 500px;
      background: var(--color-primary);
      top: -200px;
      right: -100px;
      animation-delay: 0s;
    }

    .orb-2 {
      width: 400px;
      height: 400px;
      background: var(--color-purple);
      bottom: -150px;
      left: -100px;
      animation-delay: -7s;
    }

    .orb-3 {
      width: 300px;
      height: 300px;
      background: var(--color-cyan);
      top: 50%;
      left: 50%;
      transform: translate(-50%, -50%);
      animation-delay: -14s;
    }
  }

  .hero-content {
    position: relative;
    z-index: 1;
    max-width: 700px;
    margin: 0 auto;
  }

  .hero-badge {
    display: inline-flex;
    align-items: center;
    gap: 0.5rem;
    padding: 0.375rem 1rem;
    border-radius: 9999px;
    background: var(--color-primary-light);
    color: var(--color-primary);
    font-size: 0.875rem;
    font-weight: 500;
    margin-bottom: 1.5rem;
    border: 1px solid rgba(99, 102, 241, 0.2);

    .badge-icon {
      width: 16px;
      height: 16px;
    }
  }

  .hero-title {
    font-size: clamp(2.5rem, 6vw, 3.5rem);
    font-weight: 800;
    line-height: 1.2;
    letter-spacing: -0.03em;
    margin-bottom: 1rem;
    color: var(--text-primary);

    .gradient-text {
      background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-cyan) 50%, var(--color-purple) 100%);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
      background-clip: text;
    }
  }

  .hero-subtitle {
    font-size: 1.125rem;
    color: var(--text-secondary);
    line-height: 1.7;
    max-width: 560px;
    margin: 0 auto;
  }
}

// ========== Apps Section ==========
.apps-section {
  max-width: 1200px;
  margin: 0 auto;
  padding: 0 2rem 4rem;

  .section-header {
    text-align: center;
    margin-bottom: 3rem;

    .section-title {
      font-size: 1.75rem;
      font-weight: 700;
      color: var(--text-primary);
      margin-bottom: 0.5rem;
      letter-spacing: -0.02em;
    }

    .section-desc {
      font-size: 1rem;
      color: var(--text-secondary);
    }
  }
}

.cards-grid {
  display: grid;
  grid-template-columns: repeat(1, 1fr);
  gap: 1.5rem;
  padding: 0.5rem;

  @media (min-width: 640px) {
    grid-template-columns: repeat(2, 1fr);
  }

  @media (min-width: 1024px) {
    grid-template-columns: repeat(4, 1fr);
  }
}

.app-card {
  position: relative;
  display: flex;
  flex-direction: column;
  padding: 1.75rem;
  background: var(--bg-surface);
  border: 1px solid var(--border-color);
  border-radius: var(--radius-xl);
  text-decoration: none;
  color: inherit;
  transition: all 0.35s cubic-bezier(0.4, 0, 0.2, 1);
  overflow: hidden;
  isolation: isolate;

  .card-glow {
    position: absolute;
    inset: 0;
    background: radial-gradient(
      600px circle at var(--mouse-x, 50%) var(--mouse-y, 50%),
      var(--card-accent),
      transparent 40%
    );
    opacity: 0;
    transition: opacity 0.4s ease;
    pointer-events: none;
    z-index: -1;
  }

  .card-shine {
    position: absolute;
    top: 0;
    left: -100%;
    width: 100%;
    height: 100%;
    background: linear-gradient(
      90deg,
      transparent,
      rgba(255, 255, 255, 0.15),
      transparent
    );
    transform: skewX(-15deg);
    transition: left 0.6s ease;
    pointer-events: none;
  }

  &:hover {
    transform: translateY(-6px);
    box-shadow: var(--shadow-lg);
    border-color: transparent;

    .card-glow {
      opacity: 0.07;
    }

    .card-shine {
      left: 200%;
    }

    .card-icon-wrapper {
      transform: scale(1.08);
      box-shadow: 0 4px 16px rgba(var(--card-accent-r, 0), 0, 0, 0.2);
    }

    .arrow-icon {
      transform: translateX(4px);
      color: var(--card-accent);
    }

    .card-action {
      color: var(--card-accent);
    }
  }

  .card-icon-wrapper {
    width: 56px;
    height: 56px;
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: var(--radius-md);
    background: var(--card-accent);
    margin-bottom: 1.25rem;
    transition: all 0.35s cubic-bezier(0.4, 0, 0.2, 1);

    .card-icon {
      width: 28px;
      height: 28px;
      color: #fff;
    }
  }

  .card-body {
    flex: 1;
    margin-bottom: 1.5rem;

    .card-title {
      font-size: 1.2rem;
      font-weight: 700;
      margin-bottom: 0.5rem;
      color: var(--text-primary);
      letter-spacing: -0.01em;
    }

    .card-desc {
      font-size: 0.9rem;
      color: var(--text-secondary);
      line-height: 1.6;
    }
  }

  .card-footer {
    display: flex;
    align-items: center;
    gap: 0.375rem;
    padding-top: 1rem;
    border-top: 1px solid var(--border-light);

    .card-action {
      font-size: 0.875rem;
      font-weight: 600;
      color: var(--text-secondary);
      transition: color 0.35s ease;
    }

    .arrow-icon {
      width: 16px;
      height: 16px;
      color: var(--text-muted);
      transition: all 0.35s ease;
    }
  }
}

@keyframes float {
  0%, 100% {
    transform: translate(0, 0) scale(1);
  }
  25% {
    transform: translate(30px, -30px) scale(1.05);
  }
  50% {
    transform: translate(-20px, 20px) scale(0.95);
  }
  75% {
    transform: translate(-30px, -20px) scale(1.02);
  }
}

@media (max-width: 768px) {
  .hero {
    padding: 3rem 1rem 2.5rem;
  }

  .apps-section {
    padding: 0 1rem 3rem;
  }

  .app-card {
    padding: 1.5rem;
  }
}
</style>
