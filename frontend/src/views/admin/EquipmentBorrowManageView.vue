<template>
  <AdminLayout>
    <section class="borrow-admin">
      <header class="page-head">
        <div>
          <h1>设备借用办理</h1>
          <p class="subtitle">审核借用申请、办理领取登记与归还验收，逾期记录自动标记</p>
        </div>
        <router-link class="link" to="/admin">返回管理员端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <div class="tabs">
        <button
          v-for="item in tabs"
          :key="item.key"
          type="button"
          :class="{ active: activeTab === item.key }"
          @click="switchTab(item.key)"
        >
          {{ item.label }}
        </button>
      </div>

      <div class="filters">
        <label class="field grow">
          <span>关键词</span>
          <input
            v-model="keyword"
            type="text"
            placeholder="搜索设备名称、申请人姓名或学号"
            @keyup.enter="loadList"
          />
        </label>
        <label class="overdue-check">
          <input v-model="overdueOnly" type="checkbox" @change="loadList" />
          <span>仅看逾期</span>
        </label>
        <button type="button" class="ghost" :disabled="loading" @click="loadList">
          {{ loading ? '刷新中…' : '刷新' }}
        </button>
      </div>

      <p v-if="loading" class="muted">正在加载借用记录…</p>
      <div v-else-if="items.length" class="table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th>设备</th>
              <th>申请人</th>
              <th>数量</th>
              <th>状态</th>
              <th>时间信息</th>
              <th>逾期</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in items" :key="item.id">
              <td data-label="设备">
                <strong>{{ item.equipmentName }}</strong>
                <div class="sub">{{ item.equipmentCategory }} · {{ item.pickupLocation }}</div>
              </td>
              <td data-label="申请人">
                {{ item.applicantName }}
                <div class="sub">{{ item.applicantUserNo }}</div>
              </td>
              <td data-label="数量">{{ item.quantity }}</td>
              <td data-label="状态">
                <span class="status" :class="item.status.toLowerCase()">{{ item.statusText }}</span>
              </td>
              <td data-label="时间信息">
                <div class="time-lines">
                  <span v-if="item.reviewTime">审核 {{ formatDateTime(item.reviewTime) }}</span>
                  <span v-if="item.status === 'APPROVED' && item.lockExpireTime">
                    领取截止 {{ formatDateTime(item.lockExpireTime) }}
                  </span>
                  <span v-if="item.pickupTime">领取 {{ formatDateTime(item.pickupTime) }}</span>
                  <span v-if="item.dueTime">应还 {{ formatDateTime(item.dueTime) }}</span>
                  <span v-if="item.returnTime">归还 {{ formatDateTime(item.returnTime) }}</span>
                  <span v-if="!item.reviewTime && !item.pickupTime">—</span>
                </div>
              </td>
              <td data-label="逾期">
                <span v-if="item.overdue" class="overdue-badge">已逾期</span>
                <span v-else class="sub">—</span>
              </td>
              <td data-label="操作">
                <div class="row-actions">
                  <button
                    v-if="item.canReview"
                    type="button"
                    class="primary tiny"
                    :disabled="actingId === item.id"
                    @click="approve(item)"
                  >
                    通过
                  </button>
                  <button
                    v-if="item.canReview"
                    type="button"
                    class="danger tiny"
                    :disabled="actingId === item.id"
                    @click="openReject(item)"
                  >
                    驳回
                  </button>
                  <button
                    v-if="item.canPickup"
                    type="button"
                    class="primary tiny"
                    :disabled="actingId === item.id"
                    @click="pickup(item)"
                  >
                    领取登记
                  </button>
                  <button
                    v-if="item.canReturn"
                    type="button"
                    class="primary tiny"
                    :disabled="actingId === item.id"
                    @click="openReturn(item)"
                  >
                    归还验收
                  </button>
                  <button type="button" class="ghost tiny" @click="openDetail(item)">详情</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-else class="muted empty">没有符合条件的借用记录</p>
    </section>

    <div v-if="decision.visible" class="modal-mask" @click.self="closeDecision">
      <div class="modal narrow">
        <header class="modal-head">
          <div>
            <h2>{{ decision.mode === 'reject' ? '驳回申请' : '归还验收' }}</h2>
            <p class="modal-sub">
              {{ decision.data?.equipmentName }} · {{ decision.data?.applicantName }}
            </p>
          </div>
          <button type="button" class="close" @click="closeDecision">×</button>
        </header>
        <p v-if="decision.error" class="alert error">{{ decision.error }}</p>

        <label class="field">
          <span>{{ decision.mode === 'reject' ? '驳回原因（选填）' : '验收说明（选填）' }}</span>
          <textarea
            v-model="decision.remark"
            rows="3"
            maxlength="255"
            :placeholder="decision.mode === 'reject' ? '可填写驳回原因，写入操作日志' : '如设备完好、缺少配件等'"
          ></textarea>
        </label>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="decision.acting" @click="closeDecision">取消</button>
          <button type="button" class="primary" :disabled="decision.acting" @click="submitDecision">
            {{ decision.acting ? '提交中…' : '确认提交' }}
          </button>
        </footer>
      </div>
    </div>

    <div v-if="detail.visible" class="modal-mask" @click.self="closeDetail">
      <div class="modal wide">
        <header class="modal-head">
          <div>
            <h2>借用记录详情</h2>
            <p class="modal-sub">借用单号 #{{ detail.data?.id || detail.id }}</p>
          </div>
          <button type="button" class="close" @click="closeDetail">×</button>
        </header>
        <p v-if="detail.error" class="alert error">{{ detail.error }}</p>
        <p v-if="detail.loading" class="muted">正在加载详情…</p>

        <template v-if="detail.data && !detail.loading">
          <dl class="detail-grid">
            <dt>设备</dt>
            <dd>{{ detail.data.equipmentName }}（{{ detail.data.equipmentCategory }}）</dd>
            <dt>申请人</dt>
            <dd>{{ detail.data.applicantName }}（{{ detail.data.applicantUserNo }}）</dd>
            <dt>数量</dt>
            <dd>{{ detail.data.quantity }}</dd>
            <dt>状态</dt>
            <dd><span class="status" :class="detail.data.status.toLowerCase()">{{ detail.data.statusText }}</span></dd>
            <dt>领取地点</dt>
            <dd>{{ detail.data.pickupLocation }}</dd>
            <dt>审核</dt>
            <dd>{{ detail.data.reviewerName || '—' }} {{ formatDateTime(detail.data.reviewTime) }}</dd>
            <dt>领取</dt>
            <dd>{{ detail.data.pickupAdminName || '—' }} {{ formatDateTime(detail.data.pickupTime) }}</dd>
            <dt>应还</dt>
            <dd>{{ formatDateTime(detail.data.dueTime) || '—' }}</dd>
            <dt>归还</dt>
            <dd>{{ detail.data.returnAdminName || '—' }} {{ formatDateTime(detail.data.returnTime) }}</dd>
            <template v-if="detail.data.returnRemark">
              <dt>验收说明</dt>
              <dd>{{ detail.data.returnRemark }}</dd>
            </template>
            <template v-if="detail.data.overdue">
              <dt>逾期</dt>
              <dd class="overdue-text">已逾期</dd>
            </template>
          </dl>

          <section class="log-block">
            <h3>库存流水</h3>
            <div v-if="detail.data.stockLogs && detail.data.stockLogs.length" class="log-wrap">
              <table class="table log-table">
                <thead>
                  <tr>
                    <th>类型</th>
                    <th>数量</th>
                    <th>可用</th>
                    <th>锁定</th>
                    <th>借出</th>
                    <th>维修</th>
                    <th>操作人</th>
                    <th>时间</th>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="log in detail.data.stockLogs" :key="log.id">
                    <td>{{ log.changeTypeText || log.changeType }}</td>
                    <td>{{ log.quantity }}</td>
                    <td>{{ log.availableAfter }}</td>
                    <td>{{ log.lockedAfter }}</td>
                    <td>{{ log.borrowedAfter }}</td>
                    <td>{{ log.repairingAfter }}</td>
                    <td>{{ log.operatorName }}</td>
                    <td>{{ formatDateTime(log.createdAt) }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
            <p v-else class="muted">暂无库存流水</p>
          </section>
        </template>

        <footer class="modal-foot">
          <button type="button" class="ghost" @click="closeDetail">关闭</button>
        </footer>
      </div>
    </div>
  </AdminLayout>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import AdminLayout from '../../layouts/AdminLayout.vue'
import {
  getEquipmentBorrowDetail,
  getEquipmentBorrows,
  pickupEquipmentBorrow,
  returnEquipmentBorrow,
  reviewEquipmentBorrow
} from '../../api/equipment'

const tabs = [
  { key: 'ALL', label: '全部', status: '', overdueOnly: false },
  { key: 'PENDING', label: '待审核', status: 'PENDING', overdueOnly: false },
  { key: 'APPROVED', label: '待领取', status: 'APPROVED', overdueOnly: false },
  { key: 'BORROWED', label: '借用中', status: 'BORROWED', overdueOnly: false },
  { key: 'OVERDUE', label: '已逾期', status: 'BORROWED', overdueOnly: true }
]

const items = ref([])
const activeTab = ref('ALL')
const keyword = ref('')
const overdueOnly = ref(false)
const loading = ref(false)
const actingId = ref(null)
const errorMessage = ref('')
const successMessage = ref('')

const decision = reactive({
  visible: false,
  mode: 'reject',
  data: null,
  remark: '',
  error: '',
  acting: false
})

const detail = reactive({
  visible: false,
  id: null,
  loading: false,
  data: null,
  error: ''
})

function currentTab() {
  return tabs.find((item) => item.key === activeTab.value) || tabs[0]
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function switchTab(key) {
  activeTab.value = key
  const tab = currentTab()
  overdueOnly.value = Boolean(tab.overdueOnly)
  loadList()
}

async function loadList() {
  errorMessage.value = ''
  loading.value = true
  try {
    const tab = currentTab()
    const params = {}
    if (tab.status) params.status = tab.status
    if (tab.overdueOnly) params.overdueOnly = true
    else if (overdueOnly.value) params.overdueOnly = true
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    const body = await getEquipmentBorrows(params)
    items.value = body.data || []
  } catch (error) {
    items.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function approve(item) {
  if (actingId.value) return
  if (!window.confirm(`确认通过「${item.applicantName}」的借用申请吗？通过后将锁定库存。`)) return
  actingId.value = item.id
  errorMessage.value = ''
  try {
    const body = await reviewEquipmentBorrow(item.id, { approved: true })
    successMessage.value = body.message || '审核完成'
    await loadList()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    actingId.value = null
  }
}

function openReject(item) {
  decision.visible = true
  decision.mode = 'reject'
  decision.data = item
  decision.remark = ''
  decision.error = ''
}

async function pickup(item) {
  if (actingId.value) return
  if (!window.confirm(`确认已向「${item.applicantName}」发放「${item.equipmentName}」×${item.quantity} 吗？`)) return
  actingId.value = item.id
  errorMessage.value = ''
  try {
    const body = await pickupEquipmentBorrow(item.id)
    successMessage.value = body.message || '领取登记成功'
    await loadList()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    actingId.value = null
  }
}

function openReturn(item) {
  decision.visible = true
  decision.mode = 'return'
  decision.data = item
  decision.remark = ''
  decision.error = ''
}

function closeDecision() {
  if (decision.acting) return
  decision.visible = false
}

async function submitDecision() {
  if (decision.acting || !decision.data) return
  decision.acting = true
  decision.error = ''
  try {
    const body =
      decision.mode === 'reject'
        ? await reviewEquipmentBorrow(decision.data.id, {
            approved: false,
            remark: decision.remark.trim() || null
          })
        : await returnEquipmentBorrow(decision.data.id, {
            remark: decision.remark.trim() || null
          })
    successMessage.value = body.message || '操作成功'
    decision.visible = false
    await loadList()
  } catch (error) {
    decision.error = error.message
  } finally {
    decision.acting = false
  }
}

async function openDetail(item) {
  detail.visible = true
  detail.id = item.id
  detail.loading = true
  detail.data = null
  detail.error = ''
  try {
    const body = await getEquipmentBorrowDetail(item.id)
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

onMounted(loadList)
</script>

<style scoped>
.borrow-admin {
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
  min-width: 220px;
}

.field input,
.field textarea {
  width: 100%;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 14px;
  color: var(--color-text);
}

.field input {
  height: 38px;
}

.field textarea {
  padding: 10px;
  resize: vertical;
}

.overdue-check {
  display: flex;
  align-items: center;
  gap: 6px;
  height: 38px;
  color: var(--color-text-weak);
  font-size: 13px;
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
  color: var(--color-text-weak);
  font-size: 12px;
}

.time-lines {
  display: flex;
  flex-direction: column;
  gap: 3px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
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

.status.approved,
.status.borrowed {
  background: #e8f0fe;
  color: var(--color-primary);
}

.status.returned {
  background: #e9f7ef;
  color: #1e7e45;
}

.status.rejected,
.status.expired {
  background: #fdecec;
  color: #c0392b;
}

.status.cancelled {
  background: #f2f3f5;
  color: #8b929c;
}

.overdue-badge {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 10px;
  background: #fdecec;
  color: #c0392b;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.overdue-text {
  color: #c0392b;
  font-weight: 600;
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

.detail-grid {
  display: grid;
  grid-template-columns: 88px 1fr;
  gap: 8px 12px;
  margin: 0;
  padding: 12px;
  border-radius: 10px;
  background: #f8fafc;
  font-size: 13px;
}

.detail-grid dt {
  color: var(--color-text-weak);
}

.detail-grid dd {
  margin: 0;
}

.log-block {
  margin-top: 16px;
}

.log-block h3 {
  margin: 0 0 8px;
  font-size: 15px;
}

.log-wrap {
  overflow-x: auto;
  border: 1px solid var(--color-border);
  border-radius: 8px;
}

.log-table {
  min-width: 640px;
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
  .filters button,
  .overdue-check {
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

  .time-lines {
    align-items: flex-end;
  }

  .row-actions {
    justify-content: flex-end;
  }

  .modal-foot button {
    flex: 1;
  }

  .detail-grid {
    grid-template-columns: 72px 1fr;
  }
}
</style>
