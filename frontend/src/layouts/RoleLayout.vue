<template>
  <div class="role-layout">
    <header class="layout-header">
      <div class="brand">
        <span class="brand-mark" aria-hidden="true">校</span>
        <strong>校园学习空间服务平台</strong>
        <span class="role-tag">{{ roleLabel }}</span>
      </div>
      <div class="account">
        <span class="name">{{ authStore.user?.realName || authStore.user?.username }}</span>
        <button type="button" class="logout" @click="handleLogout">退出登录</button>
      </div>
    </header>

    <main class="layout-body">
      <slot />
    </main>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { getMe } from '../api/auth'
import { authStore } from '../stores/auth'

defineProps({
  roleLabel: { type: String, required: true }
})

const router = useRouter()

// 进入三端页面时用真实 JWT 调一次 /api/auth/me，由后端校验身份并刷新本地用户信息
onMounted(async () => {
  try {
    const body = await getMe()
    authStore.setUser(body.data)
  } catch (error) {
    // 401 时请求拦截器已清空登录态，这里回到登录页并记录原地址
    if (!authStore.token) {
      router.replace({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    }
  }
})

function handleLogout() {
  authStore.clear()
  router.replace('/login')
}
</script>

<style scoped>
.role-layout {
  min-height: 100%;
  display: flex;
  flex-direction: column;
}

/* 顶栏使用深蓝（侧边栏同色系）压住页面，底部一条蓝青渐变作为品牌线 */
.layout-header {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 60px;
  padding: 0 24px;
  background-image: var(--gradient-nav);
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.16);
}

.layout-header::after {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  height: 2px;
  background-image: linear-gradient(90deg, var(--color-primary) 0%, var(--color-accent) 55%, rgba(139, 92, 246, 0.85) 100%);
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  font-size: 15px;
  color: var(--color-on-primary);
}

.brand strong {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  font-weight: 600;
}

.brand-mark {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  border-radius: 9px;
  background-image: var(--gradient-brand);
  color: var(--color-on-primary);
  font-size: 13px;
  font-weight: 700;
  box-shadow: 0 4px 10px rgba(6, 182, 212, 0.28);
}

.role-tag {
  flex: none;
  padding: 2px 9px;
  border-radius: var(--radius-pill);
  border: 1px solid rgba(255, 255, 255, 0.22);
  background: rgba(255, 255, 255, 0.12);
  color: #dbeafe;
  font-size: 12px;
  white-space: nowrap;
}

.account {
  flex: none;
  display: flex;
  align-items: center;
  gap: 12px;
  color: rgba(226, 232, 240, 0.88);
  font-size: 13px;
}

.account .name {
  max-width: 160px;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.logout {
  height: 30px;
  padding: 0 12px;
  border: 1px solid rgba(255, 255, 255, 0.28);
  border-radius: var(--radius-sm);
  background: rgba(255, 255, 255, 0.08);
  color: var(--color-on-primary);
  font-size: 13px;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.logout:hover {
  border-color: rgba(255, 255, 255, 0.55);
  background: rgba(255, 255, 255, 0.16);
}

.layout-body {
  flex: 1;
  padding: 26px 24px 40px;
}

@media (max-width: 640px) {
  .layout-header {
    height: 56px;
    padding: 0 14px;
    gap: 10px;
  }

  .brand {
    font-size: 13.5px;
    gap: 8px;
    min-width: 0;
  }

  .brand-mark {
    width: 24px;
    height: 24px;
    border-radius: 8px;
    font-size: 12px;
  }

  .role-tag {
    padding: 1px 6px;
    font-size: 11px;
  }

  .account .name {
    display: none;
  }

  .layout-body {
    padding: 16px 14px 28px;
  }
}
</style>
