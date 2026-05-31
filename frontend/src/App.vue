<script setup lang="ts">
import { RouterLink, RouterView } from 'vue-router'
import { useDark, useToggle } from '@vueuse/core'
import { SunIcon, MoonIcon, SparklesIcon } from '@heroicons/vue/24/outline'
import { useRouter } from 'vue-router'
import { ref } from 'vue'

const isDark = useDark()
const toggleDark = useToggle(isDark)
const router = useRouter()

const currentRoute = ref(router.currentRoute.value.path)

router.beforeEach((to, from, next) => {
  if (from.path === '/chat-pdf') {
    window.dispatchEvent(new CustomEvent('cleanupChatPDF'))
  }
  currentRoute.value = to.path
  next()
})
</script>

<template>
  <div class="app" :class="{ 'dark': isDark }">
    <nav class="navbar">
      <div class="nav-inner">
        <router-link to="/" class="logo">
          <SparklesIcon class="logo-icon" />
          <span class="logo-text">Heima AI Hub</span>
        </router-link>
        <div class="nav-actions">
          <router-link to="/" class="nav-link" :class="{ active: currentRoute === '/' }">首页</router-link>
          <button @click="toggleDark()" class="theme-toggle" :title="isDark ? '切换到浅色模式' : '切换到深色模式'">
            <transition name="rotate" mode="out-in">
              <SunIcon v-if="isDark" class="icon" key="sun" />
              <MoonIcon v-else class="icon" key="moon" />
            </transition>
          </button>
        </div>
      </div>
    </nav>
    <main class="main-content">
      <router-view v-slot="{ Component }">
        <transition name="page" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </main>
  </div>
</template>

<style lang="scss">
:root {
  --navbar-height: 64px;
}

.app {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--bg-base);
}

.navbar {
  height: var(--navbar-height);
  position: sticky;
  top: 0;
  z-index: 100;
  background: var(--bg-glass);
  backdrop-filter: blur(20px) saturate(180%);
  -webkit-backdrop-filter: blur(20px) saturate(180%);
  border-bottom: 1px solid var(--border-light);
  transition: background-color var(--transition-normal), border-color var(--transition-normal);

  .nav-inner {
    max-width: 1400px;
    margin: 0 auto;
    height: 100%;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 2rem;
  }

  .logo {
    display: flex;
    align-items: center;
    gap: 0.625rem;
    text-decoration: none;
    color: var(--text-primary);
    transition: opacity var(--transition-fast);

    &:hover {
      opacity: 0.85;
    }

    .logo-icon {
      width: 28px;
      height: 28px;
      color: var(--color-primary);
    }

    .logo-text {
      font-size: 1.25rem;
      font-weight: 700;
      letter-spacing: -0.02em;
      background: linear-gradient(135deg, var(--color-primary) 0%, var(--color-purple) 100%);
      -webkit-background-clip: text;
      -webkit-text-fill-color: transparent;
      background-clip: text;
    }
  }

  .nav-actions {
    display: flex;
    align-items: center;
    gap: 0.5rem;
  }

  .nav-link {
    padding: 0.5rem 1rem;
    border-radius: var(--radius-sm);
    text-decoration: none;
    color: var(--text-secondary);
    font-size: 0.9rem;
    font-weight: 500;
    transition: all var(--transition-fast);

    &:hover {
      color: var(--text-primary);
      background: var(--color-primary-light);
    }

    &.active {
      color: var(--color-primary);
      background: var(--color-primary-light);
    }
  }

  .theme-toggle {
    position: relative;
    width: 40px;
    height: 40px;
    display: flex;
    align-items: center;
    justify-content: center;
    background: var(--bg-elevated);
    border: 1px solid var(--border-color);
    border-radius: var(--radius-sm);
    cursor: pointer;
    color: var(--text-secondary);
    transition: all var(--transition-fast);
    overflow: hidden;

    &:hover {
      color: var(--text-primary);
      border-color: var(--text-muted);
      transform: scale(1.05);
    }

    .icon {
      width: 20px;
      height: 20px;
      position: absolute;
    }
  }
}

.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
}

// 页面切换动画
.page-enter-active,
.page-leave-active {
  transition: opacity 0.25s ease, transform 0.25s ease;
}

.page-enter-from {
  opacity: 0;
  transform: translateY(8px);
}

.page-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

// 图标旋转动画
.rotate-enter-active,
.rotate-leave-active {
  transition: all 0.2s ease;
}

.rotate-enter-from {
  opacity: 0;
  transform: rotate(-90deg) scale(0.8);
}

.rotate-leave-to {
  opacity: 0;
  transform: rotate(90deg) scale(0.8);
}

@media (max-width: 768px) {
  .navbar .nav-inner {
    padding: 0 1rem;
  }

  .logo .logo-text {
    font-size: 1.1rem;
  }
}
</style>
