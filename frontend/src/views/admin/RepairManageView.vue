<template>
  <AdminLayout>
    <section class="repair-admin">
      <header class="page-head">
        <div>
          <h1>报修管理</h1>
          <p class="subtitle">查看设施报修、受理工单、更新维修进度并关闭工单</p>
        </div>
        <router-link class="link" to="/admin">返回管理员端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <section class="stat-grid">
        <article class="stat-card">
          <span>待受理</span>
          <strong>{{ stats.pendingCount }}</strong>
        </article>
        <article class="stat-card">
          <span>处理中</span>
          <strong>{{ stats.processingCount }}</strong>
        </article>
        <article class="stat-card">
          <span>已完成</span>
          <strong>{{ stats.doneCount }}</strong>
        </article>
        <article class="stat-card">
          <span>已关闭</span>
          <strong>{{ stats.closedCount }}</strong>
        </article>
        <article class="stat-card total">
          <span>工单总数</span>
          <strong>{{ stats.totalCount }}</strong>
        </article>
      </section>

      <div class="filters">
        <label class="field">
          <span>状态</span>
          <select v-model="filters.status" @change="loadTickets">
            <option value="">全部</option>
            <option value="PENDING">待受理</option>
            <option value="PROCESSING">处理中</option>
            <option value="DONE">已完成</option>
            <option value="CLOSED">已关闭</option>
          </select>
        </label>
        <label class="field">
          <span>对象类型</span>
          <select v-model="filters.targetType" @change="loadTickets">
            <option value="">全部</option>
            <option value="ROOM">房间</option>
            <option value="SEAT">座位</option>
            <option value="EQUIPMENT">设备</option>
          </select>
        </label>
        <label class="field grow">
          <span>报修人</span>
          <input v-model="filters.keyword" type="text" placeholder="姓名或学号" @keyup.enter="loadAll" />
        </label>
        <label class="field">
          <span>开始日期</span>
          <input v-model="filters.startDate" type="date" />
        </label>
        <label class="field">
          <span>结束日期</span>
          <input v-model="filters.endDate" type="date" />
        </label>
        <button type="button" class="primary" @click="loadAll">查询</button>
        <button type="button" class="ghost" @click="resetFilters">重置</button>
      </div>

      <p v-if="loading" class="muted">正在加载报修工单…</p>
      <div v-else-if="tickets.length" class="table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th>报修人</th>
              <th>报修对象</th>
              <th>问题说明</th>
              <th>状态</th>
              <th>处理人</th>
              <th>提交时间</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in tickets" :key="row.id">
              <td data-label="报修人">
                <strong>{{ row.reporterName }}</strong>
                <div class="sub">{{ row.reporterUserNo }}</div>
              </td>
              <td data-label="报修对象">
                <span class="type-badge" :class="typeClass(row.targetType)">{{ row.targetTypeText }}</span>
                <div class="sub">{{ row.targetLabel }}</div>
              </td>
              <td data-label="问题说明" class="desc-cell">
                <span>{{ row.description }}</span>
                <div class="sub">工单 #{{ row.id }}</div>
              </td>
              <td data-label="状态">
                <span class="status" :class="statusClass(row.status)">{{ row.statusText }}</span>
              </td>
              <td data-label="处理人">{{ row.handlerName || '—' }}</td>
              <td data-label="提交时间">{{ formatDateTime(row.createdAt) }}</td>
              <td data-label="操作">
                <div class="row-actions">
                  <button type="button" class="ghost tiny" @click="openDetail(row)">详情</button>
                  <button
                    v-if="row.status === 'PENDING'"
                    type="button"
                    class="primary tiny"
                    @click="openAction(row, 'accept')"
                  >
                    受理
                  </button>
                  <button
                    v-if="row.status === 'PENDING' || row.status === 'PROCESSING'"
                    type="button"
                    class="ghost tiny"
                    @click="openAction(row, 'note')"
                  >
                    进度
                  </button>
                  <button
                    v-if="row.status === 'PROCESSING'"
                    type="button"
                    class="primary tiny"
                    @click="openAction(row, 'complete')"
                  >
                    完成
                  </button>
                  <button
                    v-if="row.status === 'DONE'"
                    type="button"
                    class="primary tiny"
                    @click="openAction(row, 'close')"
                  >
                    关闭
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-else class="muted empty">没有符合条件的报修工单</p>

      <!-- 工单详情 -->
      <div v-if="detail.visible" class="modal-mask" @click.self="closeDetail">
        <div class="modal wide">
          <header class="modal-head">
            <div>
              <h2>报修详情</h2>
              <p class="modal-sub">工单 #{{ detail.data?.id }}</p>
            </div>
            <button type="button" class="close" @click="closeDetail">×</button>
          </header>

          <p v-if="detail.error" class="alert error">{{ detail.error }}</p>
          <p v-if="detail.loading" class="muted">正在加载详情…</p>

          <template v-if="detail.data && !detail.loading">
            <div class="detail-status">
              <span class="type-badge" :class="typeClass(detail.data.targetType)">
                {{ detail.data.targetTypeText }}
              </span>
              <strong>{{ detail.data.targetLabel }}</strong>
              <span class="status" :class="statusClass(detail.data.status)">{{ detail.data.statusText }}</span>
            </div>

            <div class="info-grid">
              <span>报修人</span>
              <strong>{{ detail.data.reporterName }}（{{ detail.data.reporterUserNo }}）</strong>
              <span>问题说明</span>
              <strong class="pre-line">{{ detail.data.description }}</strong>
              <span>提交时间</span>
              <strong>{{ formatDateTime(detail.data.createdAt) }}</strong>
              <span>处理人</span>
              <strong>{{ detail.data.handlerName || '尚未分配' }}</strong>
              <span>最后更新</span>
              <strong>{{ formatDateTime(detail.data.updatedAt) }}</strong>
              <span v-if="detail.data.targetType === 'EQUIPMENT'">报修数量</span>
              <strong v-if="detail.data.targetType === 'EQUIPMENT'">{{ detail.data.quantity }}</strong>
            </div>

            <section class="block">
              <h3>处理进度</h3>
              <ol class="timeline">
                <li
                  v-for="(step, index) in detail.data.progressList"
                  :key="step.id"
                  :class="{ latest: index === detail.data.progressList.length - 1 }"
                >
                  <span class="dot" :class="statusClass(step.toStatus)"></span>
                  <div class="timeline-body">
                    <div class="timeline-head">
                      <strong>{{ step.statusText }}</strong>
                      <span class="occur">{{ formatDateTime(step.createdAt) }}</span>
                    </div>
                    <p>{{ step.remark }}</p>
                    <small class="weak">操作人：{{ step.operatorName }}</small>
                  </div>
                </li>
              </ol>
            </section>

            <section class="block">
              <h3>维修结果</h3>
              <p v-if="repairResult" class="result-box">{{ repairResult }}</p>
              <p v-else class="muted">尚未完成维修。</p>
            </section>

            <footer class="modal-foot">
              <button
                v-if="detail.data.status === 'PENDING'"
                type="button"
                class="primary"
                @click="openAction(detail.data, 'accept')"
              >
                受理工单
              </button>
              <button
                v-if="detail.data.status === 'PENDING' || detail.data.status === 'PROCESSING'"
                type="button"
                class="ghost"
                @click="openAction(detail.data, 'note')"
              >
                追加进度
              </button>
              <button
                v-if="detail.data.status === 'PROCESSING'"
                type="button"
                class="primary"
                @click="openAction(detail.data, 'complete')"
              >
                完成维修
              </button>
              <button
                v-if="detail.data.status === 'DONE'"
                type="button"
                class="primary"
                @click="openAction(detail.data, 'close')"
              >
                关闭工单
              </button>
              <button type="button" class="ghost" @click="closeDetail">关闭</button>
            </footer>
          </template>
        </div>
      </div>

      <!-- 操作弹窗 -->
      <div v-if="actionModal.visible" class="modal-mask" @click.self="closeAction">
        <div class="modal narrow">
          <header class="modal-head">
            <div>
              <h2>{{ actionConfig.title }}</h2>
              <p class="modal-sub">
                {{ actionModal.ticket?.reporterName }} · {{ actionModal.ticket?.targetLabel }}
                · 工单 #{{ actionModal.ticket?.id }}
              </p>
            </div>
            <button type="button" class="close" @click="closeAction">×</button>
          </header>

          <p v-if="actionModal.error" class="alert error">{{ actionModal.error }}</p>
          <p class="action-tip">{{ actionConfig.tip }}</p>

          <label class="field">
            <span>{{ actionConfig.label }}</span>
            <textarea
              v-model="actionModal.remark"
              rows="4"
              maxlength="500"
              :placeholder="actionConfig.placeholder"
            ></textarea>
          </label>
          <p class="hint">已填写 {{ actionModal.remark.length }} / 500 字</p>

          <footer class="modal-foot">
            <button type="button" class="ghost" :disabled="actionModal.acting" @click="closeAction">取消</button>
            <button type="button" class="primary" :disabled="actionModal.acting" @click="submitAction">
              {{ actionModal.acting ? '提交中…' : actionConfig.submitText }}
            </button>
          </footer>
        </div>
      </div>
    </section>
  </AdminLayout>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AdminLayout from '../../layouts/AdminLayout.vue'
import {
  acceptRepair,
  addRepairNote,
  closeRepair,
  completeRepair,
  getAdminRepairStats,
  getAdminRepairs,
  getRepairDetail
} from '../../api/repair'

const ACTION_CONFIG = {
  accept: {
    title: '受理报修',
    label: '受理备注（选填）',
    placeholder: '如：已联系报修人，安排今日上门',
    tip: '受理后工单进入处理中，处理人记录为当前管理员。',
    submitText: '确认受理'
  },
  note: {
    title: '追加处理进度',
    label: '处理说明',
    placeholder: '如：已更换插座面板，等待复测',
    tip: '追加说明不会改变工单状态，进度记录只追加不覆盖。',
    submitText: '保存进度'
  },
  complete: {
    title: '完成维修',
    label: '维修处理结果',
    placeholder: '如：更换插座面板并测试正常，已恢复使用',
    tip: '完成后工单状态变为已完成，结果将展示给报修人。',
    submitText: '确认完成'
  },
  close: {
    title: '关闭工单',
    label: '关闭备注（选填）',
    placeholder: '如：已回访报修人，确认问题解决',
    tip: '关闭后工单进入终态，不能再受理或追加进度。',
    submitText: '确认关闭'
  }
}

const stats = ref({ pendingCount: 0, processingCount: 0, doneCount: 0, closedCount: 0, totalCount: 0 })
const tickets = ref([])
const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')

const filters = reactive({
  status: '',
  targetType: '',
  keyword: '',
  startDate: '',
  endDate: ''
})

const detail = reactive({ visible: false, loading: false, data: null, error: '' })
const actionModal = reactive({
  visible: false,
  mode: 'accept',
  ticket: null,
  remark: '',
  error: '',
  acting: false
})

const actionConfig = computed(() => ACTION_CONFIG[actionModal.mode] || ACTION_CONFIG.accept)

const repairResult = computed(() => {
  const list = detail.data?.progressList || []
  const done = list.filter((item) => item.toStatus === 'DONE')
  return done.length ? done[done.length - 1].remark : ''
})

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function statusClass(status) {
  return {
    PENDING: 'pending',
    PROCESSING: 'processing',
    DONE: 'done',
    CLOSED: 'closed'
  }[status] || ''
}

function typeClass(type) {
  return {
    ROOM: 'room-type',
    SEAT: 'seat-type',
    EQUIPMENT: 'equip-type'
  }[type] || ''
}

function filterParams(includeStatus) {
  const params = {}
  if (includeStatus && filters.status) params.status = filters.status
  if (filters.targetType) params.targetType = filters.targetType
  if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
  if (filters.startDate) params.startDate = filters.startDate
  if (filters.endDate) params.endDate = filters.endDate
  return params
}

async function loadTickets() {
  errorMessage.value = ''
  loading.value = true
  try {
    const body = await getAdminRepairs(filterParams(true))
    tickets.value = body.data || []
  } catch (error) {
    tickets.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function loadStats() {
  try {
    const body = await getAdminRepairStats(filterParams(false))
    stats.value = body.data || stats.value
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function loadAll() {
  await Promise.all([loadTickets(), loadStats()])
}

function resetFilters() {
  filters.status = ''
  filters.targetType = ''
  filters.keyword = ''
  filters.startDate = ''
  filters.endDate = ''
  loadAll()
}

async function openDetail(row) {
  detail.visible = true
  detail.loading = true
  detail.data = null
  detail.error = ''
  try {
    const body = await getRepairDetail(row.id)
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

function openAction(row, mode) {
  successMessage.value = ''
  actionModal.visible = true
  actionModal.mode = mode
  actionModal.ticket = row
  actionModal.remark = ''
  actionModal.error = ''
}

function closeAction() {
  if (actionModal.acting) return
  actionModal.visible = false
}

async function submitAction() {
  if (actionModal.acting || !actionModal.ticket) return
  const config = actionConfig.value
  const remark = actionModal.remark.trim()
  if ((actionModal.mode === 'note' || actionModal.mode === 'complete') && !remark) {
    actionModal.error = actionModal.mode === 'complete' ? '请填写维修处理结果' : '请填写处理说明'
    return
  }
  const request = {
    accept: acceptRepair,
    note: addRepairNote,
    complete: completeRepair,
    close: closeRepair
  }[actionModal.mode]

  actionModal.acting = true
  actionModal.error = ''
  try {
    const body = await request(actionModal.ticket.id, { remark: remark || null })
    successMessage.value = body.message || '操作成功'
    actionModal.visible = false
    await loadAll()
    if (detail.visible && detail.data) {
      const refreshed = await getRepairDetail(detail.data.id)
      detail.data = refreshed.data
    }
  } catch (error) {
    actionModal.error = error.message
    if (error.message && error.message.includes('状态')) {
      loadAll()
    }
  } finally {
    actionModal.acting = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
.repair-admin {
  max-width: 1180px;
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

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 14px 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.stat-card span {
  color: var(--color-text-weak);
  font-size: 12px;
}

.stat-card strong {
  font-size: 24px;
}

.stat-card.total {
  border-color: #cfe0ff;
  background: linear-gradient(180deg, #f5f9ff 0%, #fff 100%);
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
  min-width: 160px;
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

.tiny {
  height: 30px;
  padding: 0 10px;
  font-size: 12px;
}

.table-wrap {
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
  overflow-x: auto;
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.table th,
.table td {
  padding: 12px 14px;
  border-bottom: 1px solid var(--color-border);
  text-align: left;
  vertical-align: top;
}

.table th {
  background: #f8fafc;
  color: var(--color-text-weak);
  font-weight: 600;
  font-size: 12px;
  white-space: nowrap;
}

.table tr:last-child td {
  border-bottom: none;
}

.sub {
  margin-top: 4px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.desc-cell {
  max-width: 260px;
}

.desc-cell span {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  word-break: break-word;
}

.type-badge {
  padding: 3px 10px;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 600;
  display: inline-block;
}

.room-type {
  background: #e8f0fe;
  color: var(--color-primary);
}

.seat-type {
  background: #eef7f1;
  color: #1e7e45;
}

.equip-type {
  background: #f3eefc;
  color: #6b46c1;
}

.status {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
  white-space: nowrap;
}

.status.pending {
  background: #fff6e5;
  color: #b7791f;
}

.status.processing {
  background: #e8f0fe;
  color: var(--color-primary);
}

.status.done {
  background: #e9f7ef;
  color: #1e7e45;
}

.status.closed {
  background: #f2f3f5;
  color: #8b929c;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}

.weak {
  color: var(--color-text-weak);
  font-size: 12px;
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

.action-tip {
  margin: 0 0 12px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f5f8ff;
  color: var(--color-primary);
  font-size: 13px;
  line-height: 1.5;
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

.modal.wide {
  max-width: 720px;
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

.detail-status {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 12px;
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

.info-grid span {
  color: var(--color-text-weak);
}

.pre-line {
  white-space: pre-wrap;
  word-break: break-word;
}

.block {
  margin-top: 18px;
}

.block h3 {
  margin: 0 0 10px;
  font-size: 15px;
}

.timeline {
  list-style: none;
  margin: 0;
  padding: 0;
}

.timeline li {
  position: relative;
  display: flex;
  gap: 12px;
  padding: 0 0 18px 4px;
}

.timeline li::before {
  content: '';
  position: absolute;
  left: 9px;
  top: 18px;
  bottom: 0;
  width: 1px;
  background: var(--color-border);
}

.timeline li:last-child {
  padding-bottom: 0;
}

.timeline li:last-child::before {
  display: none;
}

.dot {
  width: 11px;
  height: 11px;
  margin-top: 4px;
  border-radius: 50%;
  background: #cbd5e1;
  flex: none;
  z-index: 1;
}

.dot.pending {
  background: #d69e2e;
}

.dot.processing {
  background: var(--color-primary);
}

.dot.done {
  background: #2f9e5f;
}

.dot.closed {
  background: #8b929c;
}

.timeline-body {
  flex: 1;
}

.timeline-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 4px;
  font-size: 13px;
}

.timeline-body p {
  margin: 0 0 4px;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
}

.occur {
  color: var(--color-text-weak);
  font-size: 12px;
}

.result-box {
  margin: 0;
  padding: 12px;
  border-radius: 8px;
  background: #f0f9f4;
  color: #1e7e45;
  font-size: 13px;
  line-height: 1.6;
  word-break: break-word;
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

  .filters .field.grow {
    min-width: 0;
  }

  .filters .field input,
  .filters .field select,
  .filters button {
    width: 100%;
  }

  .table-wrap {
    border: none;
    background: transparent;
    overflow-x: visible;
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

  .desc-cell {
    max-width: none;
  }

  .row-actions {
    justify-content: flex-end;
  }

  .modal-foot button {
    flex: 1;
  }

  .info-grid {
    grid-template-columns: 76px 1fr;
  }
}
</style>
