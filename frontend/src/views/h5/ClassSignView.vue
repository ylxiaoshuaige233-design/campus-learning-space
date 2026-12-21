<template>
  <div class="h5-page">
    <div class="h5-card">
      <header class="brand">
        <span class="logo">签</span>
        <div>
          <h1>课堂签到</h1>
          <p>校园学习空间服务平台</p>
        </div>
      </header>

      <div v-if="needLogin" class="state">
        <div class="state-icon">登</div>
        <h2>登录后签到</h2>
        <p class="state-text">为保护课堂信息，请先登录学生账号。登录后会回到当前签到页面。</p>
        <p v-if="!token" class="state-warn">当前链接缺少二维码令牌，请重新扫描教师展示的二维码。</p>
        <button type="button" class="primary block-btn" @click="goLogin">登录并签到</button>
      </div>

      <div v-else-if="loading" class="state">
        <div class="state-icon spin">…</div>
        <h2>正在校验签到信息</h2>
        <p class="state-text">请稍候</p>
      </div>

      <div v-else-if="errorMessage" class="state">
        <div class="state-icon danger">!</div>
        <h2>无法签到</h2>
        <p class="state-text">{{ errorMessage }}</p>
        <button type="button" class="ghost block-btn" @click="reload">重新加载</button>
      </div>

      <template v-else-if="info">
        <section class="course-card">
          <h2>{{ info.courseName }}</h2>
          <dl>
            <div>
              <dt>教学班</dt>
              <dd>{{ info.className }}</dd>
            </div>
            <div>
              <dt>上课时间</dt>
              <dd>{{ info.sessionDate }} {{ formatTime(info.sessionStart) }} - {{ formatTime(info.sessionEnd) }}</dd>
            </div>
            <div>
              <dt>教室</dt>
              <dd>{{ info.buildingName }} {{ info.roomName }}</dd>
            </div>
          </dl>
        </section>

        <section v-if="signed" class="result-card success">
          <div class="state-icon success">✓</div>
          <h2>签到成功</h2>
          <p class="state-text">{{ info.resultText }} · {{ formatDateTime(info.signTime) }}</p>
          <p class="state-text">出勤结果已提交，可在学生端查看签到记录。</p>
          <router-link class="link-btn" to="/student/attendance">查看我的签到记录</router-link>
        </section>

        <section v-else-if="info.canSign" class="result-card">
          <p class="result-message">{{ info.message }}</p>
          <button type="button" class="primary block-btn large" :disabled="submitting" @click="submitSign">
            {{ submitting ? '提交中…' : '确认签到' }}
          </button>
        </section>

        <section v-else class="result-card">
          <div :class="['state-icon', info.resultStatus ? 'info' : 'warn']">
            {{ info.resultStatus ? '✓' : '!' }}
          </div>
          <h2>{{ info.resultStatus ? info.resultText : '暂不可签到' }}</h2>
          <p class="state-text">{{ info.message }}</p>
          <p v-if="info.resultStatus === 'NORMAL' || info.resultStatus === 'LATE'" class="state-text">
            签到时间：{{ formatDateTime(info.signTime) }}
          </p>
          <p v-if="expiredHint" class="state-warn">请重新扫描教师端最新展示的二维码。</p>
        </section>

        <section v-if="authStore.roleCode === 'STUDENT'" class="footer-links">
          <router-link class="link-btn" to="/student/attendance">我的签到记录</router-link>
          <router-link class="link-btn" to="/student">返回学生首页</router-link>
        </section>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { authStore } from '../../stores/auth'
import { getSignInfo, sign } from '../../api/attendance'

const route = useRoute()
const router = useRouter()

const taskId = computed(() => Number(route.params.taskId))
const token = computed(() => (typeof route.query.token === 'string' ? route.query.token : ''))

const needLogin = ref(!authStore.token)
const loading = ref(false)
const submitting = ref(false)
const info = ref(null)
const errorMessage = ref('')
const signed = ref(false)

const expiredHint = computed(() => info.value && /二维码|重新扫码/.test(info.value.message || ''))

onMounted(async () => {
  if (!authStore.token) {
    needLogin.value = true
    return
  }
  if (authStore.roleCode !== 'STUDENT') {
    errorMessage.value = '当前账号不是学生，仅学生可以完成课堂签到'
    return
  }
  await load()
})

async function load() {
  errorMessage.value = ''
  if (!taskId.value || Number.isNaN(taskId.value)) {
    errorMessage.value = '签到任务参数不正确，请重新扫码'
    return
  }
  if (!token.value) {
    errorMessage.value = '二维码参数缺失，请重新扫码'
    return
  }
  loading.value = true
  try {
    const body = await getSignInfo(taskId.value, token.value)
    info.value = body.data
  } catch (error) {
    if (!authStore.token) {
      needLogin.value = true
    } else {
      errorMessage.value = error.message
    }
  } finally {
    loading.value = false
  }
}

async function submitSign() {
  submitting.value = true
  errorMessage.value = ''
  try {
    const body = await sign(taskId.value, token.value)
    info.value = body.data
    signed.value = true
  } catch (error) {
    if (!authStore.token) {
      needLogin.value = true
      return
    }
    errorMessage.value = error.message
  } finally {
    submitting.value = false
  }
}

function goLogin() {
  router.push({
    name: 'login',
    query: { redirect: route.fullPath }
  })
}

function reload() {
  window.location.reload()
}

function formatTime(value) {
  return value ? value.slice(0, 5) : '—'
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—'
}
</script>

<style scoped>
.h5-page {
  min-height: 100%;
  padding: 20px 16px 32px;
  background: linear-gradient(160deg, #e8f0fe 0%, #f5f7fa 45%, #eef4ff 100%);
}

.h5-card {
  width: 100%;
  max-width: 420px;
  margin: 0 auto;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 18px;
}

.logo {
  width: 44px;
  height: 44px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background: var(--color-primary);
  color: #fff;
  font-size: 18px;
  font-weight: 600;
}

.brand h1 {
  margin: 0;
  font-size: 19px;
}

.brand p {
  margin: 3px 0 0;
  color: var(--color-text-weak);
  font-size: 12px;
}

.state,
.course-card,
.result-card {
  padding: 22px 20px;
  border-radius: 16px;
  background: #fff;
  box-shadow: 0 10px 30px rgba(31, 35, 41, 0.07);
}

.state {
  text-align: center;
}

.state-icon {
  width: 52px;
  height: 52px;
  margin: 0 auto 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: #e8f0fe;
  color: var(--color-primary);
  font-size: 20px;
  font-weight: 600;
}

.state-icon.danger {
  background: #fdeceb;
  color: var(--color-danger);
}

.state-icon.success {
  background: #e8f7ee;
  color: #1e7b46;
}

.state-icon.warn {
  background: #fff4e5;
  color: #b26a00;
}

.state-icon.info {
  background: #e8f0fe;
  color: var(--color-primary);
}

.state h2,
.result-card h2 {
  margin: 0 0 8px;
  font-size: 18px;
}

.state-text {
  margin: 6px 0;
  color: var(--color-text-weak);
  font-size: 13px;
  line-height: 1.6;
}

.state-warn {
  margin: 10px 0 0;
  padding: 10px 12px;
  border-radius: 8px;
  background: #fff4e5;
  color: #b26a00;
  font-size: 12px;
  line-height: 1.5;
  text-align: left;
}

.course-card {
  margin-bottom: 14px;
}

.course-card h2 {
  margin: 0 0 12px;
  font-size: 18px;
}

.course-card dl {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.course-card dl div {
  display: flex;
  gap: 10px;
  font-size: 13px;
}

.course-card dt {
  flex: none;
  width: 64px;
  color: var(--color-text-weak);
}

.course-card dd {
  margin: 0;
  flex: 1;
  word-break: break-all;
}

.result-card {
  text-align: center;
}

.result-card.success h2 {
  color: #1e7b46;
}

.result-message {
  margin: 0 0 18px;
  color: var(--color-text);
  font-size: 14px;
  line-height: 1.6;
}

button.primary,
button.ghost,
.link-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 44px;
  padding: 0 18px;
  border-radius: 10px;
  font-size: 15px;
  text-decoration: none;
}

button.primary {
  border: 1px solid var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

button.primary:hover:not(:disabled) {
  background: var(--color-primary-dark);
}

button.ghost {
  border: 1px solid var(--color-border);
  background: #fff;
  color: var(--color-text);
}

button.large {
  min-height: 50px;
  font-size: 16px;
}

.block-btn {
  width: 100%;
  margin-top: 16px;
}

.link-btn {
  min-height: 40px;
  border: 1px solid var(--color-border);
  background: #fff;
  color: var(--color-text);
  font-size: 13px;
}

.footer-links {
  display: flex;
  gap: 10px;
  margin-top: 16px;
}

.footer-links .link-btn {
  flex: 1;
}

.spin {
  font-size: 22px;
}

@media (min-width: 480px) {
  .h5-page {
    padding-top: 40px;
  }
}
</style>
