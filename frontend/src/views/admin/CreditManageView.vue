<template>
  <AdminLayout>
    <section class="credit-admin">
      <header class="page-head">
        <div>
          <h1>信用管理</h1>
          <p class="subtitle">查看学生信用事件、记录处置并审核申诉</p>
        </div>
        <router-link class="link" to="/admin">返回管理员端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <div class="tabs">
        <button type="button" :class="{ active: activeTab === 'events' }" @click="switchTab('events')">
          信用事件
        </button>
        <button type="button" :class="{ active: activeTab === 'appeals' }" @click="switchTab('appeals')">
          申诉处理
        </button>
      </div>

      <template v-if="activeTab === 'events'">
        <div class="filters">
          <label class="field grow">
            <span>学生</span>
            <input v-model="eventFilters.keyword" type="text" placeholder="姓名或学号" @keyup.enter="loadEvents" />
          </label>
          <label class="field">
            <span>事件类型</span>
            <select v-model="eventFilters.eventType" @change="loadEvents">
              <option value="">全部</option>
              <option value="SEAT_NO_SHOW">座位爽约</option>
              <option value="TEMP_LEAVE_TIMEOUT">暂离超时</option>
              <option value="EQUIPMENT_OVERDUE">设备逾期</option>
            </select>
          </label>
          <label class="field">
            <span>处置状态</span>
            <select v-model="eventFilters.actionStatus" @change="loadEvents">
              <option value="">全部</option>
              <option value="NONE">未处置</option>
              <option value="VALID">有效</option>
              <option value="REVOKED">已撤销</option>
            </select>
          </label>
          <label class="field">
            <span>申诉状态</span>
            <select v-model="eventFilters.appealStatus" @change="loadEvents">
              <option value="">全部</option>
              <option value="NONE">未申诉</option>
              <option value="PENDING">待处理</option>
              <option value="APPROVED">已通过</option>
              <option value="REJECTED">已驳回</option>
            </select>
          </label>
          <label class="field">
            <span>开始日期</span>
            <input v-model="eventFilters.startDate" type="date" />
          </label>
          <label class="field">
            <span>结束日期</span>
            <input v-model="eventFilters.endDate" type="date" />
          </label>
          <button type="button" class="primary" @click="loadEvents">查询</button>
          <button type="button" class="ghost" @click="resetEventFilters">重置</button>
        </div>

        <p v-if="loadingEvents" class="muted">正在加载信用事件…</p>
        <div v-else-if="events.length" class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>学生</th>
                <th>事件</th>
                <th>发生时间</th>
                <th>处置</th>
                <th>申诉</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in events" :key="row.id">
                <td data-label="学生">
                  <strong>{{ row.studentName }}</strong>
                  <div class="sub">{{ row.studentUserNo }}</div>
                </td>
                <td data-label="事件">
                  <span class="type-badge" :class="typeClass(row.eventType)">{{ row.eventTypeText }}</span>
                  <div class="sub">{{ row.sourceTypeText }} #{{ row.sourceId }}</div>
                </td>
                <td data-label="发生时间">{{ formatDateTime(row.occurTime) }}</td>
                <td data-label="处置">
                  <span v-if="row.action" class="status" :class="row.action.status.toLowerCase()">
                    {{ row.action.statusText }}
                  </span>
                  <span v-else class="status none">未处置</span>
                  <div v-if="row.action" class="sub">
                    扣分 {{ row.action.scoreDelta === null ? '待配置' : row.action.scoreDelta }}
                  </div>
                  <div v-if="row.action?.restrictUntil" class="sub">
                    限制至 {{ formatDateTime(row.action.restrictUntil) }}
                  </div>
                </td>
                <td data-label="申诉">
                  <span v-if="row.appeal" class="status" :class="row.appeal.status.toLowerCase()">
                    {{ row.appeal.statusText }}
                  </span>
                  <span v-else class="sub">未申诉</span>
                </td>
                <td data-label="操作">
                  <div class="row-actions">
                    <button v-if="!row.action" type="button" class="primary tiny" @click="openAction(row)">
                      信用处置
                    </button>
                    <button type="button" class="ghost tiny" @click="openDetail(row)">详情</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-else class="muted empty">没有符合条件的信用事件</p>
      </template>

      <template v-else>
        <div class="filters">
          <label class="field">
            <span>状态</span>
            <select v-model="appealFilters.status" @change="loadAppeals">
              <option value="">全部</option>
              <option value="PENDING">待处理</option>
              <option value="APPROVED">已通过</option>
              <option value="REJECTED">已驳回</option>
            </select>
          </label>
          <label class="field grow">
            <span>学生</span>
            <input v-model="appealFilters.keyword" type="text" placeholder="姓名或学号" @keyup.enter="loadAppeals" />
          </label>
          <button type="button" class="primary" @click="loadAppeals">查询</button>
          <button type="button" class="ghost" @click="loadAppeals">刷新</button>
        </div>

        <p v-if="loadingAppeals" class="muted">正在加载申诉…</p>
        <div v-else-if="appeals.length" class="table-wrap">
          <table class="table">
            <thead>
              <tr>
                <th>学生</th>
                <th>事件</th>
                <th>申诉说明</th>
                <th>提交时间</th>
                <th>状态</th>
                <th>处理人</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="row in appeals" :key="row.id">
                <td data-label="学生">
                  <strong>{{ row.studentName }}</strong>
                  <div class="sub">{{ row.studentUserNo }}</div>
                </td>
                <td data-label="事件">
                  <span class="type-badge" :class="typeClass(row.eventType)">{{ row.eventTypeText }}</span>
                  <div class="sub">{{ formatDateTime(row.occurTime) }}</div>
                </td>
                <td data-label="申诉说明" class="reason-cell">{{ row.reason }}</td>
                <td data-label="提交时间">{{ formatDateTime(row.createdAt) }}</td>
                <td data-label="状态">
                  <span class="status" :class="row.status.toLowerCase()">{{ row.statusText }}</span>
                </td>
                <td data-label="处理人">
                  {{ row.handlerName || '—' }}
                  <div v-if="row.handleTime" class="sub">{{ formatDateTime(row.handleTime) }}</div>
                </td>
                <td data-label="操作">
                  <div class="row-actions">
                    <template v-if="row.status === 'PENDING'">
                      <button type="button" class="primary tiny" @click="openReview(row, 'approve')">通过</button>
                      <button type="button" class="danger tiny" @click="openReview(row, 'reject')">驳回</button>
                    </template>
                    <button type="button" class="ghost tiny" @click="openAppealDetail(row)">详情</button>
                  </div>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-else class="muted empty">没有符合条件的申诉</p>
      </template>
    </section>

    <!-- 事件详情 -->
    <div v-if="detail.visible" class="modal-mask" @click.self="closeDetail">
      <div class="modal wide">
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
            <span>学生</span>
            <strong>{{ detail.data.studentName }}（{{ detail.data.studentUserNo }}）</strong>
            <span>事件类型</span>
            <strong>{{ detail.data.eventTypeText }}</strong>
            <span>发生时间</span>
            <strong>{{ formatDateTime(detail.data.occurTime) }}</strong>
            <span>来源</span>
            <strong>{{ detail.data.sourceTypeText }} #{{ detail.data.sourceId }}</strong>
            <template v-if="detail.data.sourceDetail?.roomName">
              <span>房间座位</span>
              <strong>{{ detail.data.sourceDetail.roomName }} {{ detail.data.sourceDetail.seatLabel }}</strong>
              <span>预约时段</span>
              <strong>
                {{ detail.data.sourceDetail.reserveDate }}
                {{ shortTime(detail.data.sourceDetail.startTime) }}-{{ shortTime(detail.data.sourceDetail.endTime) }}
              </strong>
            </template>
            <template v-if="detail.data.sourceDetail?.equipmentName">
              <span>设备</span>
              <strong>{{ detail.data.sourceDetail.equipmentName }} ×{{ detail.data.sourceDetail.quantity }}</strong>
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
              <strong>{{ detail.data.action.scoreDelta === null ? '分值待配置' : detail.data.action.scoreDelta }}</strong>
              <span>限制截止</span>
              <strong>{{ formatDateTime(detail.data.action.restrictUntil) || '无' }}</strong>
              <template v-if="detail.data.action.status === 'REVOKED'">
                <span>撤销时间</span>
                <strong>{{ formatDateTime(detail.data.action.revokeTime) }}</strong>
              </template>
            </div>
            <p v-else class="muted">尚未处置。</p>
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
            <p v-else class="muted">尚未申诉。</p>
          </section>

          <footer class="modal-foot">
            <button
              v-if="!detail.data.action"
              type="button"
              class="primary"
              @click="openAction(detail.data)"
            >
              信用处置
            </button>
            <button type="button" class="ghost" @click="closeDetail">关闭</button>
          </footer>
        </template>
      </div>
    </div>

    <!-- 信用处置 -->
    <div v-if="actionModal.visible" class="modal-mask" @click.self="closeAction">
      <div class="modal narrow">
        <header class="modal-head">
          <div>
            <h2>信用处置</h2>
            <p class="modal-sub">
              {{ actionModal.event?.studentName }} · {{ actionModal.event?.eventTypeText }} · 事件 #{{ actionModal.event?.id }}
            </p>
          </div>
          <button type="button" class="close" @click="closeAction">×</button>
        </header>
        <p v-if="actionModal.error" class="alert error">{{ actionModal.error }}</p>

        <div class="deduct-box">
          <span>本次扣分</span>
          <strong v-if="actionModal.event?.deductConfigured">{{ actionModal.event?.deductScore }}</strong>
          <strong v-else class="warn-text">分值未配置</strong>
          <small v-if="!actionModal.event?.deductConfigured">
            未配置扣分时必须设置限制截止时间，否则处置无实际作用。
          </small>
        </div>

        <label class="field">
          <span>限制截止时间（选填）</span>
          <input v-model="actionModal.restrictUntil" type="datetime-local" />
        </label>
        <label class="field">
          <span>处置备注（选填，写入操作日志）</span>
          <textarea v-model="actionModal.remark" rows="3" maxlength="255" placeholder="如违规说明"></textarea>
        </label>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="actionModal.acting" @click="closeAction">取消</button>
          <button type="button" class="primary" :disabled="actionModal.acting" @click="submitAction">
            {{ actionModal.acting ? '提交中…' : '确认处置' }}
          </button>
        </footer>
      </div>
    </div>

    <!-- 申诉审核 -->
    <div v-if="reviewModal.visible" class="modal-mask" @click.self="closeReview">
      <div class="modal narrow">
        <header class="modal-head">
          <div>
            <h2>{{ reviewModal.mode === 'approve' ? '通过申诉' : '驳回申诉' }}</h2>
            <p class="modal-sub">{{ reviewModal.appeal?.studentName }} · 事件 #{{ reviewModal.appeal?.eventId }}</p>
          </div>
          <button type="button" class="close" @click="closeReview">×</button>
        </header>
        <p v-if="reviewModal.error" class="alert error">{{ reviewModal.error }}</p>

        <p class="review-tip">
          {{ reviewModal.mode === 'approve'
            ? '通过后将在同一事务内撤销对应处置，学生信用记录会标记为已撤销。'
            : '驳回后原处置保持有效，申诉状态变为已驳回，且不能再次申诉。' }}
        </p>

        <label class="field">
          <span>审核备注（选填）</span>
          <textarea v-model="reviewModal.remark" rows="3" maxlength="255" placeholder="填写审核意见"></textarea>
        </label>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="reviewModal.acting" @click="closeReview">取消</button>
          <button type="button" class="primary" :disabled="reviewModal.acting" @click="submitReview">
            {{ reviewModal.acting ? '提交中…' : '确认提交' }}
          </button>
        </footer>
      </div>
    </div>

    <!-- 申诉详情 -->
    <div v-if="appealDetail.visible" class="modal-mask" @click.self="closeAppealDetail">
      <div class="modal narrow">
        <header class="modal-head">
          <div>
            <h2>申诉详情</h2>
            <p class="modal-sub">申诉 #{{ appealDetail.data?.id }}</p>
          </div>
          <button type="button" class="close" @click="closeAppealDetail">×</button>
        </header>
        <div v-if="appealDetail.data" class="info-grid">
          <span>学生</span>
          <strong>{{ appealDetail.data.studentName }}（{{ appealDetail.data.studentUserNo }}）</strong>
          <span>事件</span>
          <strong>{{ appealDetail.data.eventTypeText }} #{{ appealDetail.data.eventId }}</strong>
          <span>申诉说明</span>
          <strong>{{ appealDetail.data.reason }}</strong>
          <span>状态</span>
          <strong>{{ appealDetail.data.statusText }}</strong>
          <span>提交时间</span>
          <strong>{{ formatDateTime(appealDetail.data.createdAt) }}</strong>
          <template v-if="appealDetail.data.handleTime">
            <span>处理人</span>
            <strong>{{ appealDetail.data.handlerName || '—' }}</strong>
            <span>处理时间</span>
            <strong>{{ formatDateTime(appealDetail.data.handleTime) }}</strong>
            <span>审核备注</span>
            <strong>{{ appealDetail.data.handleRemark || '无' }}</strong>
          </template>
        </div>
        <footer class="modal-foot">
          <button type="button" class="ghost" @click="closeAppealDetail">关闭</button>
        </footer>
      </div>
    </div>
  </AdminLayout>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import AdminLayout from '../../layouts/AdminLayout.vue'
import {
  createCreditAction,
  getAdminCreditAppeals,
  getAdminCreditEvents,
  getCreditEventDetail,
  reviewCreditAppeal
} from '../../api/credit'

const activeTab = ref('events')
const events = ref([])
const appeals = ref([])
const loadingEvents = ref(false)
const loadingAppeals = ref(false)
const errorMessage = ref('')
const successMessage = ref('')

const eventFilters = reactive({
  keyword: '',
  eventType: '',
  actionStatus: '',
  appealStatus: '',
  startDate: '',
  endDate: ''
})
const appealFilters = reactive({ status: '', keyword: '' })

const detail = reactive({ visible: false, loading: false, data: null, error: '' })
const actionModal = reactive({
  visible: false,
  event: null,
  restrictUntil: '',
  remark: '',
  error: '',
  acting: false
})
const reviewModal = reactive({
  visible: false,
  mode: 'approve',
  appeal: null,
  remark: '',
  error: '',
  acting: false
})
const appealDetail = reactive({ visible: false, data: null })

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

function switchTab(value) {
  activeTab.value = value
  if (value === 'appeals') loadAppeals()
  else loadEvents()
}

async function loadEvents() {
  errorMessage.value = ''
  loadingEvents.value = true
  try {
    const params = {}
    Object.entries(eventFilters).forEach(([key, value]) => {
      if (value) params[key] = value
    })
    const body = await getAdminCreditEvents(params)
    events.value = body.data || []
  } catch (error) {
    events.value = []
    errorMessage.value = error.message
  } finally {
    loadingEvents.value = false
  }
}

function resetEventFilters() {
  eventFilters.keyword = ''
  eventFilters.eventType = ''
  eventFilters.actionStatus = ''
  eventFilters.appealStatus = ''
  eventFilters.startDate = ''
  eventFilters.endDate = ''
  loadEvents()
}

async function loadAppeals() {
  errorMessage.value = ''
  loadingAppeals.value = true
  try {
    const params = {}
    if (appealFilters.status) params.status = appealFilters.status
    if (appealFilters.keyword.trim()) params.keyword = appealFilters.keyword.trim()
    const body = await getAdminCreditAppeals(params)
    appeals.value = body.data || []
  } catch (error) {
    appeals.value = []
    errorMessage.value = error.message
  } finally {
    loadingAppeals.value = false
  }
}

async function openDetail(row) {
  detail.visible = true
  detail.loading = true
  detail.data = null
  detail.error = ''
  try {
    const body = await getCreditEventDetail(row.id)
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

function openAction(row) {
  actionModal.visible = true
  actionModal.event = row
  actionModal.restrictUntil = ''
  actionModal.remark = ''
  actionModal.error = ''
}

function closeAction() {
  if (actionModal.acting) return
  actionModal.visible = false
}

async function submitAction() {
  if (actionModal.acting || !actionModal.event) return
  actionModal.error = ''
  if (!actionModal.event.deductConfigured && !actionModal.restrictUntil) {
    actionModal.error = '扣分未配置，必须设置限制截止时间'
    return
  }
  actionModal.acting = true
  try {
    const body = await createCreditAction(actionModal.event.id, {
      restrictUntil: actionModal.restrictUntil || null,
      remark: actionModal.remark.trim() || null
    })
    successMessage.value = body.message || '信用处置已记录'
    actionModal.visible = false
    detail.visible = false
    await loadEvents()
    if (activeTab.value === 'appeals') await loadAppeals()
  } catch (error) {
    actionModal.error = error.message
  } finally {
    actionModal.acting = false
  }
}

function openReview(appeal, mode) {
  reviewModal.visible = true
  reviewModal.mode = mode
  reviewModal.appeal = appeal
  reviewModal.remark = ''
  reviewModal.error = ''
}

function closeReview() {
  if (reviewModal.acting) return
  reviewModal.visible = false
}

async function submitReview() {
  if (reviewModal.acting || !reviewModal.appeal) return
  reviewModal.acting = true
  reviewModal.error = ''
  try {
    const body = await reviewCreditAppeal(reviewModal.appeal.id, {
      approved: reviewModal.mode === 'approve',
      remark: reviewModal.remark.trim() || null
    })
    successMessage.value = body.message || '申诉已处理'
    reviewModal.visible = false
    await Promise.all([loadAppeals(), loadEvents()])
  } catch (error) {
    reviewModal.error = error.message
  } finally {
    reviewModal.acting = false
  }
}

function openAppealDetail(row) {
  appealDetail.visible = true
  appealDetail.data = row
}

function closeAppealDetail() {
  appealDetail.visible = false
}

onMounted(loadEvents)
</script>

<style scoped>
.credit-admin {
  max-width: 1240px;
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
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 14px;
}

.tabs button {
  height: 34px;
  padding: 0 16px;
  border: 1px solid var(--color-border);
  border-radius: 17px;
  background: #fff;
  color: var(--color-text-weak);
  font-size: 13px;
}

.tabs button.active {
  border-color: var(--color-primary);
  background: #e8f0fe;
  color: var(--color-primary);
  font-weight: 600;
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

.field.grow {
  flex: 1;
  min-width: 180px;
}

.field input,
.field select,
.field textarea {
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 14px;
  color: var(--color-text);
}

.field input,
.field select {
  height: 38px;
  min-width: 140px;
  padding: 0 10px;
}

.field textarea {
  width: 100%;
  padding: 10px;
  resize: vertical;
}

.primary,
.ghost,
.danger {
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

.danger {
  border: 1px solid #e8b4ae;
  background: #fff;
  color: #c0392b;
}

.tiny {
  height: 30px;
  padding: 0 10px;
  font-size: 12px;
}

.table-wrap {
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
  overflow: hidden;
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.table th,
.table td {
  padding: 12px 14px;
  text-align: left;
  border-bottom: 1px solid #eef1f5;
  vertical-align: top;
}

.table th {
  background: #f8fafc;
  color: var(--color-text-weak);
  font-weight: 500;
  white-space: nowrap;
}

.table tbody tr:last-child td {
  border-bottom: none;
}

.sub {
  margin-top: 3px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.reason-cell {
  max-width: 240px;
  word-break: break-word;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.type-badge {
  display: inline-block;
  padding: 2px 9px;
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

.status {
  display: inline-block;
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
  max-width: 640px;
  max-height: 90vh;
  overflow-y: auto;
  padding: 20px;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.25);
}

.modal.narrow {
  max-width: 480px;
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

.deduct-box {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 12px;
  border-radius: 10px;
  background: #f8fafc;
  font-size: 13px;
  margin-bottom: 12px;
}

.deduct-box span {
  color: var(--color-text-weak);
}

.deduct-box strong {
  font-size: 20px;
}

.deduct-box .warn-text {
  color: #b7791f;
  font-size: 15px;
}

.deduct-box small {
  color: var(--color-text-weak);
  font-size: 12px;
}

.review-tip {
  margin: 0 0 12px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f8fafc;
  color: var(--color-text-weak);
  font-size: 13px;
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

@media (max-width: 760px) {
  .filters {
    flex-direction: column;
    align-items: stretch;
  }

  .filters .field input,
  .filters .field select,
  .filters button {
    width: 100%;
  }

  .table-wrap {
    border: none;
    background: transparent;
  }

  .table,
  .table thead,
  .table tbody,
  .table tr,
  .table td {
    display: block;
    width: 100%;
  }

  .table thead {
    display: none;
  }

  .table tr {
    margin-bottom: 12px;
    border: 1px solid var(--color-border);
    border-radius: 10px;
    background: #fff;
    overflow: hidden;
  }

  .table td {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    gap: 12px;
    padding: 10px 14px;
    text-align: right;
  }

  .table td::before {
    content: attr(data-label);
    flex: none;
    color: var(--color-text-weak);
    font-size: 12px;
  }

  .reason-cell {
    max-width: none;
  }

  .row-actions {
    justify-content: flex-end;
  }

  .modal-foot button {
    flex: 1;
  }

  .info-grid {
    grid-template-columns: 72px 1fr;
  }
}
</style>
