<template>
  <AdminLayout>
    <section class="audit-page">
      <header class="page-head">
        <div>
          <h1>教室预约审核</h1>
          <p class="subtitle">待审核申请不占用教室，审核通过后写入教室占用</p>
        </div>
        <router-link class="link" to="/admin">返回管理员端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <div class="filters">
        <label class="field">
          <span>状态</span>
          <select v-model="filters.status" @change="loadList">
            <option value="">全部状态</option>
            <option value="PENDING">待审核</option>
            <option value="APPROVED">已通过</option>
            <option value="REJECTED">已驳回</option>
            <option value="CANCELLED">已取消</option>
            <option value="FINISHED">已结束</option>
          </select>
        </label>
        <label class="field">
          <span>日期</span>
          <input v-model="filters.date" type="date" @change="loadList" />
        </label>
        <label class="field">
          <span>房间</span>
          <select v-model="filters.roomId" @change="loadList">
            <option value="">全部房间</option>
            <option v-for="room in rooms" :key="room.id" :value="room.id">
              {{ room.buildingName }} · {{ room.roomName }}
            </option>
          </select>
        </label>
        <button type="button" class="ghost" @click="resetFilters">重置</button>
        <button type="button" class="ghost" :disabled="loading" @click="loadList">
          {{ loading ? '刷新中…' : '刷新' }}
        </button>
      </div>

      <p v-if="loading" class="muted">正在加载预约申请…</p>

      <div v-else-if="items.length" class="list">
        <article v-for="item in items" :key="item.id" class="row-card">
          <div class="row-main">
            <div class="row-head">
              <strong>{{ item.applicantName }}<span class="user-no">{{ item.applicantUserNo }}</span></strong>
              <span class="status" :class="item.status.toLowerCase()">{{ item.statusText }}</span>
            </div>
            <p class="room-line">{{ item.buildingName }} · {{ item.roomName }}</p>
            <p class="time-line">{{ item.reserveDate }} {{ toHHmm(item.startTime) }} - {{ toHHmm(item.endTime) }}</p>
            <p class="meta">人数 {{ item.peopleCount }} · 用途：{{ item.purpose }}</p>
            <p v-if="item.rejectReason" class="reject">驳回原因：{{ item.rejectReason }}</p>
          </div>
          <div class="row-actions">
            <button type="button" class="ghost" @click="openDetail(item)">查看详情</button>
          </div>
        </article>
      </div>

      <p v-else class="muted empty">没有符合条件的预约申请</p>
    </section>

    <div v-if="detail.visible" class="modal-mask" @click.self="closeDetail">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>预约详情</h2>
            <p class="modal-sub">{{ detail.data?.applicantName }} · {{ detail.data?.roomName }}</p>
          </div>
          <button type="button" class="close" @click="closeDetail">×</button>
        </header>

        <p v-if="detail.error" class="alert error">{{ detail.error }}</p>

        <dl v-if="detail.data" class="detail-grid">
          <dt>申请人</dt>
          <dd>{{ detail.data.applicantName }}（{{ detail.data.applicantUserNo }}）</dd>
          <dt>房间</dt>
          <dd>{{ detail.data.buildingName }} · {{ detail.data.roomName }}</dd>
          <dt>日期</dt>
          <dd>{{ detail.data.reserveDate }}</dd>
          <dt>时间</dt>
          <dd>{{ toHHmm(detail.data.startTime) }} - {{ toHHmm(detail.data.endTime) }}</dd>
          <dt>人数</dt>
          <dd>{{ detail.data.peopleCount }} 人（容量 {{ detail.data.capacity }}）</dd>
          <dt>用途</dt>
          <dd>{{ detail.data.purpose }}</dd>
          <dt>状态</dt>
          <dd><span class="status" :class="detail.data.status.toLowerCase()">{{ detail.data.statusText }}</span></dd>
          <template v-if="detail.data.reviewerName">
            <dt>审核人</dt>
            <dd>{{ detail.data.reviewerName }}</dd>
            <dt>审核时间</dt>
            <dd>{{ formatDateTime(detail.data.reviewTime) }}</dd>
          </template>
          <template v-if="detail.data.rejectReason">
            <dt>驳回原因</dt>
            <dd class="reject-text">{{ detail.data.rejectReason }}</dd>
          </template>
          <dt>申请时间</dt>
          <dd>{{ formatDateTime(detail.data.createdAt) }}</dd>
        </dl>

        <div v-if="detail.data?.status === 'PENDING'" class="review-area">
          <div v-if="detail.rejecting" class="reject-box">
            <label class="field">
              <span>驳回原因（必填）</span>
              <textarea v-model="detail.rejectReason" rows="3" maxlength="255" placeholder="请说明驳回原因"></textarea>
            </label>
            <div class="reject-actions">
              <button type="button" class="ghost" :disabled="detail.acting" @click="detail.rejecting = false">
                返回
              </button>
              <button type="button" class="danger" :disabled="detail.acting" @click="reject">
                {{ detail.acting ? '处理中…' : '确认驳回' }}
              </button>
            </div>
          </div>
          <div v-else class="review-actions">
            <button type="button" class="danger" :disabled="detail.acting" @click="detail.rejecting = true">
              驳回
            </button>
            <button type="button" class="primary" :disabled="detail.acting" @click="approve">
              {{ detail.acting ? '处理中…' : '审核通过' }}
            </button>
          </div>
        </div>

        <footer v-else class="modal-foot">
          <button type="button" class="ghost" @click="closeDetail">关闭</button>
        </footer>
      </div>
    </div>
  </AdminLayout>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import AdminLayout from '../../layouts/AdminLayout.vue'
import { getRooms } from '../../api/seat'
import {
  getAdminRoomReservation,
  getAdminRoomReservations,
  reviewRoomReservation
} from '../../api/roomReservation'

const items = ref([])
const rooms = ref([])
const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')

const filters = reactive({ status: '', date: '', roomId: '' })

const detail = reactive({
  visible: false,
  data: null,
  error: '',
  rejecting: false,
  rejectReason: '',
  acting: false
})

function toHHmm(value) {
  return value ? value.slice(0, 5) : ''
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

async function loadRooms() {
  try {
    const body = await getRooms({})
    rooms.value = (body.data || []).filter((room) => room.roomType !== 'STUDY')
  } catch (error) {
    rooms.value = []
  }
}

async function loadList() {
  errorMessage.value = ''
  loading.value = true
  try {
    const params = {}
    if (filters.status) params.status = filters.status
    if (filters.date) params.date = filters.date
    if (filters.roomId !== '') params.roomId = filters.roomId
    const body = await getAdminRoomReservations(params)
    items.value = body.data || []
  } catch (error) {
    items.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  filters.status = ''
  filters.date = ''
  filters.roomId = ''
  loadList()
}

async function openDetail(item) {
  detail.visible = true
  detail.data = item
  detail.error = ''
  detail.rejecting = false
  detail.rejectReason = ''
  detail.acting = false
  try {
    const body = await getAdminRoomReservation(item.id)
    detail.data = body.data
  } catch (error) {
    detail.error = error.message
  }
}

function closeDetail() {
  if (detail.acting) return
  detail.visible = false
}

async function approve() {
  if (detail.acting) return
  const confirmed = window.confirm(
    `确认通过 ${detail.data.applicantName} 的预约吗？通过后将占用 ${detail.data.buildingName} ${detail.data.roomName} 的对应时段。`
  )
  if (!confirmed) return
  await doReview(true, '')
}

async function reject() {
  if (detail.acting) return
  if (!detail.rejectReason.trim()) {
    detail.error = '请填写驳回原因'
    return
  }
  await doReview(false, detail.rejectReason.trim())
}

async function doReview(approved, rejectReason) {
  detail.error = ''
  successMessage.value = ''
  detail.acting = true
  try {
    const body = await reviewRoomReservation(detail.data.id, { approved, rejectReason })
    successMessage.value = body.message || '审核完成'
    detail.visible = false
    await loadList()
  } catch (error) {
    detail.error = error.message
  } finally {
    detail.acting = false
  }
}

onMounted(() => {
  loadRooms()
  loadList()
})
</script>

<style scoped>
.audit-page {
  max-width: 1000px;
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

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
  margin-bottom: 18px;
  padding: 14px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  color: var(--color-text-weak);
}

.field input,
.field select,
.field textarea {
  height: 38px;
  min-width: 140px;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 14px;
  color: var(--color-text);
}

.field textarea {
  height: auto;
  padding: 10px;
  resize: vertical;
}

.ghost,
.primary,
.danger {
  height: 38px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 13px;
}

.ghost {
  border: 1px solid var(--color-border);
  background: #fff;
  color: var(--color-text);
}

.primary {
  border: 1px solid var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.danger {
  border: 1px solid #e8b4ae;
  background: #fff;
  color: #c0392b;
}

.list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.row-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.row-main {
  min-width: 0;
}

.row-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 6px;
}

.user-no {
  margin-left: 8px;
  color: var(--color-text-weak);
  font-size: 12px;
  font-weight: normal;
}

.room-line {
  margin: 0 0 4px;
  font-size: 14px;
}

.time-line {
  margin: 0 0 4px;
  color: var(--color-text-weak);
}

.meta {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
}

.reject {
  margin: 6px 0 0;
  color: #c0392b;
  font-size: 12px;
}

.status {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
}

.status.pending {
  background: #fff6e5;
  color: #b7791f;
}

.status.approved {
  background: #e9f7ef;
  color: #1e7e45;
}

.status.rejected {
  background: #fdecec;
  color: #c0392b;
}

.status.cancelled,
.status.finished {
  background: #f2f3f5;
  color: #8b929c;
}

.row-actions {
  flex: none;
}

.empty {
  padding: 40px 0;
  text-align: center;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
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
  max-width: 600px;
  max-height: 90vh;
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
  margin: 0 0 4px;
  font-size: 18px;
}

.modal-sub {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 13px;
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
}

.detail-grid {
  display: grid;
  grid-template-columns: 84px 1fr;
  gap: 10px 14px;
  margin: 0 0 18px;
  padding: 14px;
  border-radius: 10px;
  background: #f8fafc;
}

dt {
  color: var(--color-text-weak);
  font-size: 13px;
}

dd {
  margin: 0;
  font-size: 14px;
  word-break: break-all;
}

.reject-text {
  color: #c0392b;
}

.review-area {
  border-top: 1px solid var(--color-border);
  padding-top: 16px;
}

.review-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
}

.reject-box .field textarea {
  width: 100%;
}

.reject-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 12px;
}

.modal-foot {
  display: flex;
  justify-content: flex-end;
  border-top: 1px solid var(--color-border);
  padding-top: 16px;
}

@media (max-width: 640px) {
  .row-card {
    flex-direction: column;
    align-items: stretch;
  }

  .row-actions button {
    width: 100%;
  }

  .filters button {
    flex: 1;
  }
}
</style>
