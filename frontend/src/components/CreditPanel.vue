<template>
  <section class="credit-page">
    <header class="page-head">
      <div>
        <h1>我的信用</h1>
        <p class="subtitle">查看信用事件、处置记录与申诉结果</p>
      </div>
      <router-link class="link" :to="backTo">返回 →</router-link>
    </header>

    <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
    <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

    <section class="summary-grid">
      <article class="summary-card score">
        <span class="label">当前信用分</span>
        <strong v-if="summary.scoreEnabled">{{ summary.currentScore }}</strong>
        <strong v-else class="muted-value">未启用</strong>
        <small v-if="summary.scoreEnabled">初始分 {{ summary.initialScore }}，有效扣分 {{ summary.validDelta }}</small>
        <small v-else>初始分尚未在系统配置中设置</small>
      </article>
      <article class="summary-card">
        <span class="label">有效处置</span>
        <strong>{{ summary.validActionCount }}</strong>
        <small>共 {{ summary.eventCount }} 条信用事件</small>
      </article>
      <article class="summary-card">
        <span class="label">待处理申诉</span>
        <strong>{{ summary.pendingAppealCount }}</strong>
        <small>管理员处理后可在事件详情查看结果</small>
      </article>
      <article class="summary-card">
        <span class="label">预约限制截止</span>
        <strong class="small-value">{{ formatDateTime(summary.restrictUntil) || '无' }}</strong>
        <small>限制只做记录与展示</small>
      </article>
    </section>

    <div class="filters">
      <label class="field">
        <span>事件类型</span>
        <select v-model="eventType" @change="loadEvents">
          <option value="">全部类型</option>
          <option value="SEAT_NO_SHOW">座位爽约</option>
          <option value="TEMP_LEAVE_TIMEOUT">暂离超时</option>
          <option value="EQUIPMENT_OVERDUE">设备逾期</option>
        </select>
      </label>
      <button type="button" class="ghost" :disabled="loading" @click="refreshAll">
        {{ loading ? '刷新中…' : '刷新' }}
      </button>
    </div>

    <p v-if="loading" class="muted">正在加载信用记录…</p>
    <div v-else-if="events.length" class="event-list">
      <article v-for="item in events" :key="item.id" class="event-card">
        <div class="card-head">
          <div class="head-left">
            <span class="type-badge" :class="typeClass(item.eventType)">{{ item.eventTypeText }}</span>
            <span class="occur">{{ formatDateTime(item.occurTime) }}</span>
          </div>
          <span v-if="item.action" class="status" :class="item.action.status.toLowerCase()">
            {{ item.action.statusText }}
          </span>
          <span v-else class="status none">未处置</span>
        </div>

        <p class="meta">
          来源：{{ item.sourceTypeText }} #{{ item.sourceId }}
          <template v-if="item.sourceDetail">
            <template v-if="item.sourceDetail.roomName">
              · {{ item.sourceDetail.roomName }} {{ item.sourceDetail.seatLabel }}
              {{ item.sourceDetail.reserveDate }} {{ shortTime(item.sourceDetail.startTime) }}-{{ shortTime(item.sourceDetail.endTime) }}
            </template>
            <template v-else-if="item.sourceDetail.equipmentName">
              · {{ item.sourceDetail.equipmentName }} ×{{ item.sourceDetail.quantity }}
            </template>
          </template>
        </p>

        <div class="facts">
          <span>
            扣分：
            <strong v-if="item.action && item.action.scoreDelta !== null">{{ item.action.scoreDelta }}</strong>
            <strong v-else-if="item.action" class="weak">分值待配置</strong>
            <strong v-else class="weak">—</strong>
          </span>
          <span v-if="item.action">
            限制截止：{{ formatDateTime(item.action.restrictUntil) || '无' }}
          </span>
          <span v-if="item.action && item.action.status === 'REVOKED'" class="revoked">
            已于 {{ formatDateTime(item.action.revokeTime) }} 撤销
          </span>
        </div>

        <div v-if="item.appeal" class="appeal-line">
          申诉：<span class="status" :class="item.appeal.status.toLowerCase()">{{ item.appeal.statusText }}</span>
          <span v-if="item.appeal.handleRemark" class="weak">审核备注：{{ item.appeal.handleRemark }}</span>
        </div>

        <div class="card-foot">
          <span class="weak">事件 #{{ item.id }}</span>
          <div class="actions">
            <button type="button" class="ghost small" @click="openDetail(item)">查看详情</button>
            <button v-if="item.canAppeal" type="button" class="primary small" @click="openAppeal(item)">
              提交申诉
            </button>
          </div>
        </div>
      </article>
    </div>
    <p v-else class="muted empty">暂无信用事件</p>

    <div v-if="detail.visible" class="modal-mask" @click.self="closeDetail">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>信用事件详情</h2>
            <p class="modal-sub">事件 #{{ detail.data?.id }}</p>
          </div>
          <button type="button" class="close" @click="closeDetail">×</button>
        </header>

        <p v-if="detail.error" class="alert error">{{ detail.error }}</p>
        <p v-if="detail.loading" class="muted">正在加载详情…</p>

        <template v-if="detail.data && !detail.loading">
          <div class="info-grid">
            <span>事件类型</span>
            <strong>{{ detail.data.eventTypeText }}</strong>
            <span>发生时间</span>
            <strong>{{ formatDateTime(detail.data.occurTime) }}</strong>
            <span>来源</span>
            <strong>{{ detail.data.sourceTypeText }} #{{ detail.data.sourceId }}</strong>
            <template v-if="detail.data.sourceDetail?.roomName">
              <span>房间座位</span>
              <strong>
                {{ detail.data.sourceDetail.roomName }} {{ detail.data.sourceDetail.seatLabel }}
              </strong>
              <span>预约时段</span>
              <strong>
                {{ detail.data.sourceDetail.reserveDate }}
                {{ shortTime(detail.data.sourceDetail.startTime) }}-{{ shortTime(detail.data.sourceDetail.endTime) }}
              </strong>
            </template>
            <template v-if="detail.data.sourceDetail?.equipmentName">
              <span>设备</span>
              <strong>
                {{ detail.data.sourceDetail.equipmentName }} ×{{ detail.data.sourceDetail.quantity }}
              </strong>
              <span>应还时间</span>
              <strong>{{ formatDateTime(detail.data.sourceDetail.dueTime) || '—' }}</strong>
            </template>
          </div>

          <section class="block">
            <h3>处置记录</h3>
            <div v-if="detail.data.action" class="info-grid compact">
              <span>状态</span>
              <strong>{{ detail.data.action.statusText }}</strong>
              <span>扣分</span>
              <strong>
                {{ detail.data.action.scoreDelta === null ? '分值待配置' : detail.data.action.scoreDelta }}
              </strong>
              <span>限制截止</span>
              <strong>{{ formatDateTime(detail.data.action.restrictUntil) || '无' }}</strong>
              <template v-if="detail.data.action.status === 'REVOKED'">
                <span>撤销时间</span>
                <strong>{{ formatDateTime(detail.data.action.revokeTime) }}</strong>
              </template>
            </div>
            <p v-else class="muted">管理员尚未对该事件进行处置。</p>
          </section>

          <section class="block">
            <h3>申诉记录</h3>
            <div v-if="detail.data.appeal" class="info-grid compact">
              <span>状态</span>
              <strong>{{ detail.data.appeal.statusText }}</strong>
              <span>申诉说明</span>
              <strong>{{ detail.data.appeal.reason }}</strong>
              <span>提交时间</span>
              <strong>{{ formatDateTime(detail.data.appeal.createdAt) }}</strong>
              <template v-if="detail.data.appeal.handleTime">
                <span>审核时间</span>
                <strong>{{ formatDateTime(detail.data.appeal.handleTime) }}</strong>
                <span>审核备注</span>
                <strong>{{ detail.data.appeal.handleRemark || '无' }}</strong>
              </template>
            </div>
            <p v-else class="muted">尚未提交申诉。</p>
          </section>

          <footer class="modal-foot">
            <button
              v-if="detail.data.canAppeal"
              type="button"
              class="primary"
              @click="openAppeal(detail.data)"
            >
              提交申诉
            </button>
            <button type="button" class="ghost" @click="closeDetail">关闭</button>
          </footer>
        </template>
      </div>
    </div>

    <div v-if="appeal.visible" class="modal-mask" @click.self="closeAppeal">
      <div class="modal narrow">
        <header class="modal-head">
          <div>
            <h2>提交信用申诉</h2>
            <p class="modal-sub">{{ appeal.event?.eventTypeText }} · 事件 #{{ appeal.event?.id }}</p>
          </div>
          <button type="button" class="close" @click="closeAppeal">×</button>
        </header>
        <p v-if="appeal.error" class="alert error">{{ appeal.error }}</p>

        <label class="field">
          <span>申诉说明</span>
          <textarea
            v-model="appeal.reason"
            rows="4"
            maxlength="500"
            placeholder="请说明申诉理由，最多 500 字"
          ></textarea>
        </label>
        <p class="hint">每个信用事件只能提交一次申诉，审核结果可在事件详情中查看。</p>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="appeal.acting" @click="closeAppeal">取消</button>
          <button type="button" class="primary" :disabled="appeal.acting" @click="submitAppeal">
            {{ appeal.acting ? '提交中…' : '提交申诉' }}
          </button>
        </footer>
      </div>
    </div>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import {
  getCreditEventDetail,
  getCreditSummary,
  getMyCreditEvents,
  submitCreditAppeal
} from '../api/credit'

defineProps({
  backTo: { type: String, default: '/student' }
})

const summary = ref({
  initialScore: null,
  validDelta: 0,
  currentScore: null,
  scoreEnabled: false,
  eventCount: 0,
  validActionCount: 0,
  pendingAppealCount: 0,
  restrictUntil: null
})
const events = ref([])
const eventType = ref('')
const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')

const detail = reactive({
  visible: false,
  loading: false,
  data: null,
  error: ''
})

const appeal = reactive({
  visible: false,
  event: null,
  reason: '',
  acting: false,
  error: ''
})

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function shortTime(value) {
  return value ? value.slice(0, 5) : ''
}

function typeClass(type) {
  if (type === 'SEAT_NO_SHOW') return 'danger-type'
  if (type === 'TEMP_LEAVE_TIMEOUT') return 'warn-type'
  return 'equip-type'
}

async function loadSummary() {
  try {
    const body = await getCreditSummary()
    summary.value = body.data || summary.value
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function loadEvents() {
  errorMessage.value = ''
  loading.value = true
  try {
    const params = {}
    if (eventType.value) params.eventType = eventType.value
    const body = await getMyCreditEvents(params)
    events.value = body.data || []
  } catch (error) {
    events.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function refreshAll() {
  await Promise.all([loadSummary(), loadEvents()])
}

async function openDetail(item) {
  detail.visible = true
  detail.loading = true
  detail.data = null
  detail.error = ''
  try {
    const body = await getCreditEventDetail(item.id)
    detail.data = body.data
  } catch (error) {
    detail.error = error.message
  } finally {
    detail.loading = false
  }
}

function closeDetail() {
  detail.visible = false
}

function openAppeal(item) {
  appeal.visible = true
  appeal.event = item
  appeal.reason = ''
  appeal.error = ''
}

function closeAppeal() {
  if (appeal.acting) return
  appeal.visible = false
}

async function submitAppeal() {
  if (appeal.acting || !appeal.event) return
  if (!appeal.reason.trim()) {
    appeal.error = '请填写申诉说明'
    return
  }
  appeal.acting = true
  appeal.error = ''
  try {
    const body = await submitCreditAppeal(appeal.event.id, { reason: appeal.reason.trim() })
    successMessage.value = body.message || '申诉已提交'
    appeal.visible = false
    detail.visible = false
    await refreshAll()
  } catch (error) {
    appeal.error = error.message
  } finally {
    appeal.acting = false
  }
}

onMounted(refreshAll)
</script>

<style scoped>
.credit-page {
  max-width: 1120px;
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

.summary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.summary-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.summary-card.score {
  border-color: #cfe0ff;
  background: linear-gradient(180deg, #f5f9ff 0%, #fff 100%);
}

.summary-card .label {
  color: var(--color-text-weak);
  font-size: 12px;
}

.summary-card strong {
  font-size: 26px;
  color: var(--color-text);
}

.summary-card strong.muted-value {
  color: #9aa1ab;
  font-size: 20px;
}

.summary-card strong.small-value {
  font-size: 15px;
}

.summary-card small {
  color: var(--color-text-weak);
  font-size: 12px;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
  margin-bottom: 16px;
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

.field select,
.field textarea {
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 14px;
  color: var(--color-text);
}

.field select {
  height: 38px;
  min-width: 160px;
  padding: 0 10px;
}

.field textarea {
  width: 100%;
  padding: 10px;
  resize: vertical;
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

.event-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.event-card {
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.head-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.type-badge {
  padding: 3px 10px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 600;
}

.danger-type {
  background: #fdecec;
  color: #c0392b;
}

.warn-type {
  background: #fff6e5;
  color: #b7791f;
}

.equip-type {
  background: #eef1f5;
  color: #5c6470;
}

.occur {
  color: var(--color-text-weak);
  font-size: 12px;
}

.meta {
  margin: 0 0 8px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.facts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
  font-size: 13px;
}

.facts .weak {
  color: var(--color-text-weak);
  font-weight: 400;
}

.facts .revoked {
  color: #8b929c;
}

.appeal-line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  font-size: 13px;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 12px;
  flex-wrap: wrap;
}

.actions {
  display: flex;
  gap: 8px;
}

.status {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
  white-space: nowrap;
}

.status.valid {
  background: #e9f7ef;
  color: #1e7e45;
}

.status.revoked,
.status.rejected {
  background: #fdecec;
  color: #c0392b;
}

.status.pending {
  background: #fff6e5;
  color: #b7791f;
}

.status.approved {
  background: #e8f0fe;
  color: var(--color-primary);
}

.status.none {
  background: #f2f3f5;
  color: #8b929c;
}

.weak {
  color: var(--color-text-weak);
  font-size: 12px;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}

.empty {
  padding: 40px 0;
  text-align: center;
}

.hint {
  margin: 8px 0 0;
  color: var(--color-text-weak);
  font-size: 12px;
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
  max-width: 620px;
  max-height: 90vh;
  overflow-y: auto;
  padding: 20px;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.25);
}

.modal.narrow {
  max-width: 460px;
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

.info-grid {
  display: grid;
  grid-template-columns: 88px 1fr;
  gap: 8px 12px;
  padding: 12px;
  border-radius: 10px;
  background: #f8fafc;
  font-size: 13px;
}

.info-grid.compact {
  background: #fff;
  border: 1px solid var(--color-border);
}

.info-grid span {
  color: var(--color-text-weak);
}

.block {
  margin-top: 16px;
}

.block h3 {
  margin: 0 0 8px;
  font-size: 15px;
}

.modal-foot {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
  border-top: 1px solid var(--color-border);
  padding-top: 16px;
}

@media (max-width: 640px) {
  .summary-grid {
    grid-template-columns: 1fr 1fr;
  }

  .filters {
    flex-direction: column;
    align-items: stretch;
  }

  .filters .field select,
  .filters button {
    width: 100%;
  }

  .modal-foot button {
    flex: 1;
  }
}
</style>
