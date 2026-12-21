<template>
  <section class="notice-page">
    <header class="page-head">
      <div>
        <h1>通知与公告</h1>
        <p class="subtitle">查看校园公告与个人业务通知</p>
      </div>
      <router-link class="link" :to="backTo">返回 →</router-link>
    </header>

    <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
    <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

    <div class="tabs">
      <button type="button" :class="{ active: tab === 'announcement' }" @click="switchTab('announcement')">
        公告
        <span class="count">{{ announcements.length }}</span>
      </button>
      <button type="button" :class="{ active: tab === 'notification' }" @click="switchTab('notification')">
        我的通知
        <span v-if="summary.unreadCount > 0" class="unread-badge">{{ summary.unreadCount }}</span>
      </button>
    </div>

    <!-- 公告 -->
    <section v-if="tab === 'announcement'" class="panel">
      <div class="toolbar">
        <label class="search">
          <input v-model="announcementKeyword" type="text" placeholder="搜索公告标题或内容" @keyup.enter="loadAnnouncements" />
        </label>
        <button type="button" class="ghost" :disabled="announcementLoading" @click="loadAnnouncements">
          {{ announcementLoading ? '搜索中…' : '搜索' }}
        </button>
      </div>

      <p v-if="announcementLoading" class="muted">正在加载公告…</p>
      <div v-else-if="announcements.length" class="announcement-list">
        <article v-for="item in announcements" :key="item.id" class="announcement-card">
          <div class="card-head">
            <h3>{{ item.title }}</h3>
            <span class="publish-time">{{ formatDateTime(item.publishTime) }}</span>
          </div>
          <p class="content-preview">{{ item.content }}</p>
          <div class="card-foot">
            <span class="weak">发布人：{{ item.publisherName || '管理员' }}</span>
            <button type="button" class="ghost small" @click="openAnnouncement(item)">阅读全文</button>
          </div>
        </article>
      </div>
      <p v-else class="muted empty">暂无已发布公告</p>
    </section>

    <!-- 我的通知 -->
    <section v-else class="panel">
      <div class="toolbar notification-toolbar">
        <div class="read-tabs">
          <button
            v-for="option in readOptions"
            :key="option.value"
            type="button"
            :class="{ active: readFilter === option.value }"
            @click="setReadFilter(option.value)"
          >
            {{ option.label }}
          </button>
        </div>
        <label class="field">
          <span>分类</span>
          <select v-model="categoryFilter" @change="loadNotifications">
            <option value="">全部分类</option>
            <option v-for="item in categories" :key="item.value" :value="item.value">{{ item.label }}</option>
          </select>
        </label>
        <button type="button" class="ghost" :disabled="notificationLoading" @click="loadNotifications">
          {{ notificationLoading ? '刷新中…' : '刷新' }}
        </button>
        <button
          type="button"
          class="primary"
          :disabled="summary.unreadCount === 0 || markingAll"
          @click="markAllRead"
        >
          {{ markingAll ? '处理中…' : '全部已读' }}
        </button>
      </div>

      <p v-if="notificationLoading" class="muted">正在加载通知…</p>
      <div v-else-if="notifications.length" class="notification-list">
        <article
          v-for="item in notifications"
          :key="item.id"
          class="notification-card"
          :class="{ unread: item.readFlag === 0 }"
          @click="openNotification(item)"
        >
          <span class="dot" :class="{ on: item.readFlag === 0 }"></span>
          <div class="notification-body">
            <div class="notification-head">
              <div class="head-left">
                <span class="category" :class="categoryClass(item.category)">{{ item.categoryText }}</span>
                <strong :class="{ bold: item.readFlag === 0 }">{{ item.title }}</strong>
              </div>
              <span class="time">{{ formatDateTime(item.createdAt) }}</span>
            </div>
            <p class="content-preview">{{ item.content }}</p>
          </div>
          <button
            v-if="item.readFlag === 0"
            type="button"
            class="ghost tiny"
            @click.stop="markRead(item)"
          >
            标为已读
          </button>
        </article>
      </div>
      <p v-else class="muted empty">暂无通知</p>
    </section>

    <!-- 公告详情 -->
    <div v-if="announcementDetail.visible" class="modal-mask" @click.self="closeAnnouncement">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>{{ announcementDetail.data?.title }}</h2>
            <p class="modal-sub">
              {{ announcementDetail.data?.publisherName || '管理员' }}
              · {{ formatDateTime(announcementDetail.data?.publishTime) }}
            </p>
          </div>
          <button type="button" class="close" @click="closeAnnouncement">×</button>
        </header>
        <p v-if="announcementDetail.error" class="alert error">{{ announcementDetail.error }}</p>
        <p class="announcement-content">{{ announcementDetail.data?.content }}</p>
        <footer class="modal-foot">
          <button type="button" class="ghost" @click="closeAnnouncement">关闭</button>
        </footer>
      </div>
    </div>

    <!-- 通知详情 -->
    <div v-if="notificationDetail.visible" class="modal-mask" @click.self="closeNotification">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>{{ notificationDetail.data?.title }}</h2>
            <p class="modal-sub">
              <span class="category" :class="categoryClass(notificationDetail.data?.category)">
                {{ notificationDetail.data?.categoryText }}
              </span>
              · {{ formatDateTime(notificationDetail.data?.createdAt) }}
            </p>
          </div>
          <button type="button" class="close" @click="closeNotification">×</button>
        </header>
        <p v-if="notificationDetail.error" class="alert error">{{ notificationDetail.error }}</p>
        <p class="notification-content">{{ notificationDetail.data?.content }}</p>
        <footer class="modal-foot">
          <button
            v-if="notificationDetail.data?.readFlag === 0"
            type="button"
            class="primary"
            :disabled="markingOne"
            @click="markRead(notificationDetail.data)"
          >
            {{ markingOne ? '处理中…' : '标为已读' }}
          </button>
          <button type="button" class="ghost" @click="closeNotification">关闭</button>
        </footer>
      </div>
    </div>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { getAnnouncement, getAnnouncements } from '../api/announcement'
import {
  getNotification,
  getNotificationSummary,
  getNotifications,
  markAllNotificationsRead,
  markNotificationRead
} from '../api/notification'

defineProps({
  backTo: { type: String, default: '/student' }
})

const readOptions = [
  { value: '', label: '全部' },
  { value: '0', label: '未读' },
  { value: '1', label: '已读' }
]
const categories = [
  { value: 'AUDIT', label: '审核结果' },
  { value: 'CHECKIN', label: '签到提醒' },
  { value: 'RESERVATION', label: '预约变更' },
  { value: 'REPAIR', label: '报修进度' },
  { value: 'ACTIVITY', label: '活动通知' },
  { value: 'CREDIT', label: '信用通知' }
]

const tab = ref('announcement')
const errorMessage = ref('')
const successMessage = ref('')

const announcements = ref([])
const announcementLoading = ref(false)
const announcementKeyword = ref('')
const announcementDetail = reactive({ visible: false, data: null, error: '' })

const notifications = ref([])
const notificationLoading = ref(false)
const categoryFilter = ref('')
const readFilter = ref('')
const summary = ref({ unreadCount: 0, totalCount: 0 })
const markingOne = ref(false)
const markingAll = ref(false)
const notificationDetail = reactive({ visible: false, data: null, error: '' })

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function categoryClass(category) {
  return {
    AUDIT: 'cat-audit',
    CHECKIN: 'cat-checkin',
    RESERVATION: 'cat-reservation',
    REPAIR: 'cat-repair',
    ACTIVITY: 'cat-activity',
    CREDIT: 'cat-credit'
  }[category] || ''
}

function switchTab(next) {
  tab.value = next
  errorMessage.value = ''
  successMessage.value = ''
  if (next === 'notification') {
    loadSummary()
  }
}

async function loadAnnouncements() {
  announcementLoading.value = true
  errorMessage.value = ''
  try {
    const params = announcementKeyword.value.trim() ? { keyword: announcementKeyword.value.trim() } : {}
    const body = await getAnnouncements(params)
    announcements.value = body.data || []
  } catch (error) {
    announcements.value = []
    errorMessage.value = error.message
  } finally {
    announcementLoading.value = false
  }
}

async function loadNotifications() {
  notificationLoading.value = true
  errorMessage.value = ''
  try {
    const params = {}
    if (categoryFilter.value) params.category = categoryFilter.value
    if (readFilter.value !== '') params.readFlag = readFilter.value
    const body = await getNotifications(params)
    notifications.value = body.data || []
  } catch (error) {
    notifications.value = []
    errorMessage.value = error.message
  } finally {
    notificationLoading.value = false
  }
}

async function loadSummary() {
  try {
    const body = await getNotificationSummary()
    summary.value = body.data || { unreadCount: 0, totalCount: 0 }
  } catch (error) {
    errorMessage.value = error.message
  }
}

function setReadFilter(value) {
  readFilter.value = value
  loadNotifications()
}

async function openAnnouncement(item) {
  announcementDetail.visible = true
  announcementDetail.data = item
  announcementDetail.error = ''
  try {
    const body = await getAnnouncement(item.id)
    announcementDetail.data = body.data
  } catch (error) {
    announcementDetail.error = error.message
  }
}

function closeAnnouncement() {
  announcementDetail.visible = false
}

async function openNotification(item) {
  notificationDetail.visible = true
  notificationDetail.data = item
  notificationDetail.error = ''
  try {
    const body = await getNotification(item.id)
    notificationDetail.data = body.data
  } catch (error) {
    notificationDetail.error = error.message
  }
}

function closeNotification() {
  notificationDetail.visible = false
}

async function markRead(item) {
  if (!item || markingOne.value) return
  markingOne.value = true
  errorMessage.value = ''
  try {
    await markNotificationRead(item.id)
    successMessage.value = '已标记为已读'
    const row = notifications.value.find((entry) => entry.id === item.id)
    if (row) row.readFlag = 1
    if (notificationDetail.data?.id === item.id) {
      notificationDetail.data.readFlag = 1
    }
    await loadSummary()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    markingOne.value = false
  }
}

async function markAllRead() {
  if (markingAll.value) return
  markingAll.value = true
  errorMessage.value = ''
  try {
    const body = await markAllNotificationsRead()
    successMessage.value = `已将 ${body.data ?? 0} 条通知标记为已读`
    notifications.value.forEach((item) => { item.readFlag = 1 })
    if (notificationDetail.data) notificationDetail.data.readFlag = 1
    await loadSummary()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    markingAll.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadAnnouncements(), loadNotifications(), loadSummary()])
})
</script>

<style scoped>
.notice-page {
  max-width: 1080px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

h1 {
  margin: 0 0 6px;
  font-size: 22px;
}

.subtitle {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 13px;
}

.link {
  color: var(--color-primary);
  font-size: 13px;
  white-space: nowrap;
  text-decoration: none;
}

.alert {
  margin: 0 0 16px;
  padding: 10px 14px;
  border-radius: 8px;
  font-size: 13px;
}

.alert.error {
  background: #fdecec;
  color: #c0392b;
}

.alert.success {
  background: #e9f7ef;
  color: #1e7e45;
}

.tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 16px;
  border-bottom: 1px solid var(--color-border);
}

.tabs button {
  position: relative;
  padding: 10px 18px;
  border: none;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: var(--color-text-weak);
  font-size: 14px;
}

.tabs button.active {
  border-bottom-color: var(--color-primary);
  color: var(--color-primary);
  font-weight: 600;
}

.count {
  margin-left: 6px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.unread-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 18px;
  height: 18px;
  margin-left: 6px;
  padding: 0 5px;
  border-radius: 9px;
  background: #e53e3e;
  color: #fff;
  font-size: 11px;
}

.panel {
  min-height: 200px;
}

.toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 10px;
  margin-bottom: 14px;
}

.search {
  flex: 1;
  min-width: 200px;
}

.search input {
  width: 100%;
  height: 38px;
  padding: 0 12px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  font-size: 14px;
}

.notification-toolbar {
  justify-content: space-between;
}

.read-tabs {
  display: flex;
  gap: 6px;
}

.read-tabs button {
  height: 32px;
  padding: 0 12px;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: #fff;
  font-size: 12px;
}

.read-tabs button.active {
  border-color: var(--color-primary);
  background: #e8f0fe;
  color: var(--color-primary);
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  color: var(--color-text-weak);
}

.field select {
  height: 38px;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 14px;
}

.primary,
.ghost {
  height: 38px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 13px;
}

.primary {
  border: 1px solid var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.ghost {
  border: 1px solid var(--color-border);
  background: #fff;
  color: var(--color-text);
}

.small {
  height: 32px;
  padding: 0 12px;
}

.tiny {
  height: 30px;
  padding: 0 10px;
  font-size: 12px;
  flex: none;
}

.announcement-list,
.notification-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.announcement-card {
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
}

.card-head h3 {
  margin: 0;
  font-size: 16px;
  line-height: 1.5;
}

.publish-time {
  color: var(--color-text-weak);
  font-size: 12px;
  white-space: nowrap;
}

.content-preview {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  margin: 0 0 10px;
  color: var(--color-text);
  font-size: 13px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.weak {
  color: var(--color-text-weak);
  font-size: 12px;
}

.notification-card {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
  cursor: pointer;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.notification-card:hover {
  border-color: #c7d7f5;
  box-shadow: 0 4px 14px rgba(31, 79, 191, 0.06);
}

.notification-card.unread {
  background: linear-gradient(90deg, #f7faff 0%, #fff 45%);
  border-color: #dbe6fb;
}

.dot {
  width: 8px;
  height: 8px;
  margin-top: 7px;
  border-radius: 50%;
  background: transparent;
  flex: none;
}

.dot.on {
  background: #e53e3e;
  box-shadow: 0 0 0 3px rgba(229, 62, 62, 0.12);
}

.notification-body {
  flex: 1;
  min-width: 0;
}

.notification-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 6px;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.head-left strong {
  font-size: 14px;
  font-weight: 500;
}

.head-left strong.bold {
  font-weight: 700;
}

.category {
  padding: 2px 8px;
  border-radius: 9px;
  font-size: 11px;
  white-space: nowrap;
}

.cat-audit {
  background: #e8f0fe;
  color: #1f4fbf;
}

.cat-checkin {
  background: #fff6e5;
  color: #b7791f;
}

.cat-reservation {
  background: #eef7f1;
  color: #1e7e45;
}

.cat-repair {
  background: #fdeeee;
  color: #c0392b;
}

.cat-activity {
  background: #f3eefc;
  color: #6b46c1;
}

.cat-credit {
  background: #eef1f5;
  color: #4a5568;
}

.time {
  color: var(--color-text-weak);
  font-size: 12px;
  white-space: nowrap;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}

.empty {
  padding: 40px 0;
  text-align: center;
}

.modal-mask {
  position: fixed;
  inset: 0;
  z-index: 30;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: rgba(17, 24, 39, 0.45);
}

.modal {
  width: 100%;
  max-width: 660px;
  max-height: 88vh;
  overflow-y: auto;
  padding: 20px;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.25);
}

.modal-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.modal-head h2 {
  margin: 0 0 6px;
  font-size: 19px;
  line-height: 1.45;
}

.modal-sub {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}

.close {
  width: 30px;
  height: 30px;
  border: none;
  border-radius: 6px;
  background: #f2f3f5;
  color: var(--color-text-weak);
  font-size: 18px;
  line-height: 1;
  flex: none;
}

.announcement-content,
.notification-content {
  margin: 0;
  color: var(--color-text);
  font-size: 14px;
  line-height: 1.9;
  white-space: pre-wrap;
  word-break: break-word;
}

.modal-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

@media (max-width: 640px) {
  .notification-head {
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
  }

  .notification-toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .notification-toolbar .field select,
  .notification-toolbar button {
    width: 100%;
  }

  .read-tabs {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
  }

  .toolbar .search {
    min-width: 0;
  }

  .card-head {
    flex-direction: column;
    gap: 4px;
  }

  .notification-card {
    padding: 12px;
  }

  .modal-foot button {
    flex: 1;
  }
}
</style>
