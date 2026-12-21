<template>
  <StudentLayout>
    <section class="reservation-page">
      <header class="page-head">
        <div>
          <h1>我的预约</h1>
          <p class="subtitle">只显示当前登录账号的座位预约记录</p>
        </div>
        <router-link class="link" to="/student/seat">去预约座位 →</router-link>
      </header>

      <div class="filters">
        <label class="field">
          <span>日期</span>
          <input v-model="date" type="date" @change="loadReservations" />
        </label>
        <label class="field">
          <span>状态</span>
          <select v-model="status" @change="loadReservations">
            <option value="">全部状态</option>
            <option value="WAIT_CHECKIN">待签到</option>
            <option value="IN_USE">使用中</option>
            <option value="TEMP_LEAVE">暂离中</option>
            <option value="FINISHED">已完成</option>
            <option value="CANCELLED">已取消</option>
            <option value="RELEASED">已释放</option>
          </select>
        </label>
        <button type="button" class="ghost" @click="resetFilters">重置</button>
      </div>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <div v-if="loading" class="muted">正在加载…</div>

      <div v-else-if="reservations.length" class="cards">
        <article v-for="item in reservations" :key="item.id" class="card">
          <div class="card-head">
            <strong>{{ item.buildingName }} · {{ item.roomName }}</strong>
            <span class="status" :class="item.status.toLowerCase()">{{ item.statusText }}</span>
          </div>
          <p class="seat-line">座位 {{ item.seatLabel }}（{{ item.rowNo }} 排 {{ item.colNo }} 列）</p>
          <p class="time-line">{{ item.reserveDate }} {{ item.startTime }} - {{ item.endTime }}</p>
          <p class="meta">签到期限：{{ formatDateTime(item.checkinDeadline) }}</p>
          <p v-if="item.checkinTime" class="meta">签到时间：{{ formatDateTime(item.checkinTime) }}</p>
          <p v-if="item.leaveStart" class="meta">暂离时间：{{ formatDateTime(item.leaveStart) }}</p>
          <p v-if="item.status === 'TEMP_LEAVE'" class="meta">
            暂离期限：{{ item.leaveDeadline ? formatDateTime(item.leaveDeadline) : '未配置' }}
          </p>
          <p v-if="item.actualEndTime" class="meta">实际结束：{{ formatDateTime(item.actualEndTime) }}</p>
          <p v-if="item.releaseReason" class="meta">释放原因：{{ releaseReasonText(item.releaseReason) }}</p>
          <div class="actions">
            <template v-if="item.status === 'WAIT_CHECKIN'">
              <button
                type="button"
                class="primary"
                :disabled="isActing(item.id)"
                @click="checkIn(item)"
              >
                {{ buttonLabel(item, 'checkin', '到场签到') }}
              </button>
              <button
                type="button"
                class="danger"
                :disabled="isActing(item.id)"
                @click="cancel(item)"
              >
                {{ buttonLabel(item, 'cancel', '取消预约') }}
              </button>
            </template>
            <template v-else-if="item.status === 'IN_USE'">
              <button
                type="button"
                class="secondary"
                :disabled="isActing(item.id)"
                @click="leave(item)"
              >
                {{ buttonLabel(item, 'leave', '暂时离开') }}
              </button>
              <button
                type="button"
                class="danger"
                :disabled="isActing(item.id)"
                @click="finish(item)"
              >
                {{ buttonLabel(item, 'finish', '提前结束') }}
              </button>
            </template>
            <template v-else-if="item.status === 'TEMP_LEAVE'">
              <button
                type="button"
                class="primary"
                :disabled="isActing(item.id)"
                @click="returnSeat(item)"
              >
                {{ buttonLabel(item, 'return', '返回座位') }}
              </button>
              <button
                type="button"
                class="danger"
                :disabled="isActing(item.id)"
                @click="finish(item)"
              >
                {{ buttonLabel(item, 'finish', '提前结束') }}
              </button>
            </template>
          </div>
        </article>
      </div>

      <p v-else class="muted empty">暂无预约记录</p>
    </section>
  </StudentLayout>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import StudentLayout from '../../layouts/StudentLayout.vue'
import {
  cancelSeatReservation,
  checkInSeatReservation,
  finishSeatReservation,
  getMyReservations,
  leaveSeatReservation,
  returnSeatReservation
} from '../../api/seat'

const reservations = ref([])
const date = ref('')
const status = ref('')
const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const actionKey = ref('')

const RELEASE_REASON_TEXTS = {
  NO_SHOW: '超时未签到',
  LEAVE_TIMEOUT: '暂离超时'
}

function formatDateTime(value) {
  if (!value) return ''
  return value.replace('T', ' ').slice(0, 16)
}

function releaseReasonText(reason) {
  return RELEASE_REASON_TEXTS[reason] || reason
}

function isActing(id) {
  return actionKey.value.startsWith(`${id}:`)
}

function buttonLabel(item, type, label) {
  return actionKey.value === `${item.id}:${type}` ? '处理中…' : label
}

async function loadReservations() {
  errorMessage.value = ''
  loading.value = true
  try {
    const params = {}
    if (date.value) params.date = date.value
    if (status.value) params.status = status.value
    const body = await getMyReservations(params)
    reservations.value = body.data
  } catch (error) {
    reservations.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  date.value = ''
  status.value = ''
  successMessage.value = ''
  loadReservations()
}

async function runAction(item, type, confirmText, action) {
  if (actionKey.value) return
  if (!window.confirm(confirmText)) return
  errorMessage.value = ''
  successMessage.value = ''
  actionKey.value = `${item.id}:${type}`
  try {
    const body = await action(item.id)
    successMessage.value = body.message || '操作成功'
    await loadReservations()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    actionKey.value = ''
  }
}

function checkIn(item) {
  return runAction(
    item,
    'checkin',
    `确认现在签到 ${item.reserveDate} ${item.startTime}-${item.endTime} 的座位吗？签到后进入使用中。`,
    checkInSeatReservation
  )
}

function leave(item) {
  return runAction(
    item,
    'leave',
    '确认暂时离开吗？暂离期间座位仍为你保留，但不能被他人预约。',
    leaveSeatReservation
  )
}

function returnSeat(item) {
  return runAction(item, 'return', '确认返回座位吗？', returnSeatReservation)
}

function finish(item) {
  return runAction(
    item,
    'finish',
    '确认提前结束本次预约吗？结束后不可恢复，剩余时段将被释放。',
    finishSeatReservation
  )
}

function cancel(item) {
  return runAction(
    item,
    'cancel',
    `确认取消 ${item.reserveDate} ${item.startTime}-${item.endTime} 的座位预约吗？`,
    cancelSeatReservation
  )
}

onMounted(loadReservations)
</script>

<style scoped>
.reservation-page {
  max-width: 960px;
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

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 14px;
  margin-bottom: 18px;
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 13px;
  color: var(--color-text-weak);
}

.field input,
.field select {
  height: 38px;
  min-width: 150px;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 14px;
  color: var(--color-text);
}

.ghost {
  height: 38px;
  padding: 0 16px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  color: var(--color-text);
  font-size: 13px;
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

.cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 14px;
}

.card {
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 10px;
}

.status {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
}

.status.wait_checkin {
  background: #e8f0fe;
  color: var(--color-primary);
}

.status.in_use {
  background: #e9f7ef;
  color: #1e7e45;
}

.status.temp_leave {
  background: #fff6e5;
  color: #b7791f;
}

.status.cancelled,
.status.released {
  background: #f2f3f5;
  color: #8b929c;
}

.seat-line {
  margin: 0 0 6px;
  font-size: 14px;
}

.time-line {
  margin: 0 0 6px;
  color: var(--color-text-weak);
}

.meta {
  margin: 0 0 4px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.actions {
  margin-top: 12px;
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.actions button {
  height: 34px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 13px;
}

.primary {
  border: 1px solid var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.secondary {
  border: 1px solid #c8d6e5;
  background: #fff;
  color: var(--color-text);
}

.danger {
  border: 1px solid #e8b4ae;
  background: #fff;
  color: #c0392b;
}

.actions button:disabled {
  opacity: 0.6;
}

@media (max-width: 480px) {
  .actions button {
    flex: 1;
  }
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}

.empty {
  padding: 40px 0;
  text-align: center;
}
</style>
