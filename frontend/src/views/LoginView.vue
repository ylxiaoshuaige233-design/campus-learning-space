<template>
  <div class="login-page">
    <div class="login-panel">
      <section class="brand-side">
        <span class="brand-glow" aria-hidden="true"></span>
        <span class="brand-ring" aria-hidden="true"></span>

        <div class="brand-mark" aria-hidden="true">校</div>
        <h1>校园学习空间服务平台</h1>
        <p class="brand-desc">座位预约 · 教室预约 · 设备借还 · 课堂签到</p>
      </section>

      <section class="form-side">
        <h2>账号登录</h2>
        <p class="subtitle">请使用学号 / 工号对应的账号登录</p>

        <form @submit.prevent="handleSubmit">
          <label class="field">
            <span>账号</span>
            <input
              v-model.trim="form.username"
              type="text"
              autocomplete="username"
              placeholder="请输入账号"
              maxlength="64"
            />
          </label>

          <label class="field">
            <span>密码</span>
            <input
              v-model="form.password"
              type="password"
              autocomplete="current-password"
              placeholder="请输入密码"
              maxlength="64"
            />
          </label>

          <p v-if="errorMessage" class="error">{{ errorMessage }}</p>

          <button type="submit" :disabled="loading">
            {{ loading ? '登录中…' : '登录' }}
          </button>
        </form>
      </section>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login } from '../api/auth'
import { authStore } from '../stores/auth'
import { roleHome } from '../router'

const router = useRouter()
const route = useRoute()
const form = reactive({ username: '', password: '' })
const loading = ref(false)
const errorMessage = ref('')

/**
 * 只接受站内相对路径，拒绝协议、域名、//、反斜杠和登录页自身，
 * 防止开放重定向。H5 扫码页的 taskId 与 token 都在 redirect 中保留。
 */
function safeRedirect(value) {
  if (typeof value !== 'string' || !value.startsWith('/')) {
    return ''
  }
  if (value.startsWith('//') || value.includes('\\') || value.startsWith('/login')) {
    return ''
  }
  return value
}

async function handleSubmit() {
  errorMessage.value = ''

  if (!form.username) {
    errorMessage.value = '账号不能为空'
    return
  }
  if (!form.password) {
    errorMessage.value = '密码不能为空'
    return
  }

  loading.value = true
  try {
    // 真实调用后端 POST /api/auth/login，不使用任何模拟数据
    const body = await login({ username: form.username, password: form.password })
    const { token, user } = body.data
    authStore.setLogin(token, user)
    const home = roleHome[user.roleCode]
    if (!home) {
      authStore.clear()
      errorMessage.value = `未知角色：${user.roleCode}`
      return
    }
    // 扫码签到等场景登录后回到原站内地址，非站内地址一律回角色首页
    const redirect = safeRedirect(route.query.redirect)
    await router.replace(redirect || home)
  } catch (error) {
    // 直接展示后端返回的 message
    errorMessage.value = error.message || '登录失败'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px 24px;
}

.login-panel {
  display: grid;
  grid-template-columns: 1.05fr 1fr;
  width: 100%;
  max-width: 860px;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: 18px;
  background: var(--color-surface);
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.12);
}

/* 品牌区：深蓝底 + 低对比蓝青光斑，只做氛围，不影响文字对比度 */
.brand-side {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 12px;
  padding: 44px 36px;
  overflow: hidden;
  background-image: var(--gradient-nav);
  color: var(--color-on-primary);
}

.brand-glow {
  position: absolute;
  top: -90px;
  right: -70px;
  width: 280px;
  height: 280px;
  border-radius: 50%;
  background-image: radial-gradient(circle, rgba(6, 182, 212, 0.42), transparent 68%);
  pointer-events: none;
}

.brand-ring {
  position: absolute;
  left: -110px;
  bottom: -150px;
  width: 260px;
  height: 260px;
  border-radius: 50%;
  border: 26px solid rgba(6, 182, 212, 0.16);
  pointer-events: none;
}

.brand-mark {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  margin-bottom: 4px;
  border-radius: 13px;
  background-image: var(--gradient-brand);
  font-size: 19px;
  font-weight: 700;
  box-shadow: 0 10px 22px rgba(6, 182, 212, 0.3);
}

.brand-side h1 {
  position: relative;
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  line-height: 1.4;
  letter-spacing: 0.4px;
}

.brand-desc {
  position: relative;
  margin: 0;
  color: #cbd9f2;
  font-size: 13px;
  line-height: 1.7;
}

.form-side {
  padding: 44px 40px;
}

.form-side h2 {
  margin: 0 0 6px;
  color: var(--color-heading);
  font-size: 20px;
  font-weight: 600;
}

.subtitle {
  margin: 0 0 24px;
  color: var(--color-text-weak);
  font-size: 13px;
}

.field {
  display: block;
  margin-bottom: 18px;
}

.field span {
  display: block;
  margin-bottom: 6px;
  color: var(--color-text-weak);
  font-size: 13px;
}

.field input {
  width: 100%;
  height: 42px;
  padding: 0 12px;
  border-radius: var(--radius);
  font-size: 14px;
}

.field input:focus {
  border-color: var(--color-primary);
  box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.14);
}

.error {
  margin: 0 0 16px;
  color: var(--color-danger);
  font-size: 13px;
}

button {
  width: 100%;
  height: 42px;
  border: none;
  border-radius: var(--radius);
  background-image: linear-gradient(120deg, var(--color-primary) 0%, #2f7ff0 60%, var(--color-accent) 140%);
  color: var(--color-on-primary);
  font-size: 15px;
  font-weight: 500;
  box-shadow: 0 8px 18px rgba(37, 99, 235, 0.24);
  transition: box-shadow 0.18s ease, filter 0.18s ease;
}

button:hover:not(:disabled) {
  filter: brightness(1.05);
  box-shadow: 0 10px 22px rgba(37, 99, 235, 0.3);
}

@media (max-width: 720px) {
  .login-page {
    align-items: flex-start;
    padding: 20px 16px 32px;
  }

  .login-panel {
    grid-template-columns: 1fr;
    max-width: 420px;
    margin: 0 auto;
  }

  .brand-side {
    gap: 8px;
    padding: 26px 22px;
  }

  .brand-mark {
    width: 38px;
    height: 38px;
    font-size: 16px;
    border-radius: 11px;
  }

  .brand-ring {
    display: none;
  }

  .brand-side h1 {
    font-size: 18px;
  }

  .brand-desc {
    font-size: 12px;
  }

  .form-side {
    padding: 26px 22px 30px;
  }

  .form-side h2 {
    font-size: 18px;
  }
}
</style>
