<template>
  <section class="equipment-page">
    <header class="page-head">
      <div>
        <h1>设备借还</h1>
        <p class="subtitle">浏览可借设备、提交借用申请并查看本人的借用记录</p>
      </div>
      <router-link class="link" :to="backTo">返回 →</router-link>
    </header>

    <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
    <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

    <div class="tabs">
      <button type="button" :class="{ active: tab === 'catalog' }" @click="switchTab('catalog')">
        设备目录
      </button>
      <button type="button" :class="{ active: tab === 'mine' }" @click="switchTab('mine')">
        我的借用
      </button>
    </div>

    <template v-if="tab === 'catalog'">
      <div class="filters">
        <label class="field">
          <span>分类</span>
          <select v-model="filters.category" @change="loadEquipments">
            <option value="">全部分类</option>
            <option v-for="item in categoryOptions" :key="item" :value="item">{{ item }}</option>
          </select>
        </label>
        <label class="field grow">
          <span>关键词</span>
          <input
            v-model="filters.keyword"
            type="text"
            placeholder="搜索设备名称、分类或领取地点"
            @keyup.enter="loadEquipments"
          />
        </label>
        <button type="button" class="primary" @click="loadEquipments">查询</button>
      </div>

      <p v-if="loading" class="muted">正在加载设备…</p>
      <div v-else-if="equipments.length" class="equipment-grid">
        <article v-for="item in equipments" :key="item.id" class="equipment-card">
          <div class="card-head">
            <strong>{{ item.name }}</strong>
            <span class="status" :class="item.status.toLowerCase()">{{ item.statusText }}</span>
          </div>
          <p class="meta">分类：{{ item.category }}</p>
          <p class="stock">
            可借 <strong>{{ item.availableQty }}</strong> / 总数 {{ item.totalQty }}
          </p>
          <p class="meta">领取地点：{{ item.pickupLocation }}</p>
          <div class="card-foot">
            <span class="meta">锁定 {{ item.lockedQty }} · 借出 {{ item.borrowedQty }}</span>
            <div class="actions">
              <button type="button" class="ghost small" @click="openDetail(item)">查看详情</button>
              <button
                type="button"
                class="primary small"
                :disabled="item.status !== 'OPEN' || item.availableQty < 1"
                @click="openDetail(item)"
              >
                申请借用
              </button>
            </div>
          </div>
        </article>
      </div>
      <p v-else class="muted empty">暂无可借设备</p>
    </template>

    <template v-else>
      <div class="filters">
        <label class="field">
          <span>状态</span>
          <select v-model="myFilter" @change="loadMine">
            <option value="">全部状态</option>
            <option value="PENDING">待审核</option>
            <option value="APPROVED">待领取</option>
            <option value="BORROWED">借用中</option>
            <option value="RETURNED">已归还</option>
            <option value="REJECTED">已驳回</option>
            <option value="CANCELLED">已取消</option>
            <option value="EXPIRED">已过期</option>
          </select>
        </label>
        <button type="button" class="ghost" :disabled="loadingMine" @click="loadMine">
          {{ loadingMine ? '刷新中…' : '刷新' }}
        </button>
      </div>

      <p v-if="loadingMine" class="muted">正在加载我的借用…</p>
      <div v-else-if="myBorrows.length" class="borrow-list">
        <article v-for="item in myBorrows" :key="item.id" class="borrow-card">
          <div class="card-head">
            <strong>{{ item.equipmentName }}</strong>
            <span class="status" :class="item.status.toLowerCase()">{{ item.statusText }}</span>
          </div>
          <p class="meta">
            数量 {{ item.quantity }} · 分类 {{ item.equipmentCategory }} · 领取地点 {{ item.pickupLocation }}
          </p>
          <p v-if="item.overdue" class="overdue">已逾期，请尽快归还</p>
          <div class="timeline">
            <span v-if="item.reviewTime">审核 {{ formatDateTime(item.reviewTime) }}</span>
            <span v-if="item.status === 'APPROVED' && item.lockExpireTime">
              领取截止 {{ formatDateTime(item.lockExpireTime) }}
            </span>
            <span v-if="item.pickupTime">领取 {{ formatDateTime(item.pickupTime) }}</span>
            <span v-if="item.dueTime">应还 {{ formatDateTime(item.dueTime) }}</span>
            <span v-if="item.returnTime">归还 {{ formatDateTime(item.returnTime) }}</span>
          </div>
          <p v-if="item.returnRemark" class="meta">验收说明：{{ item.returnRemark }}</p>
          <div class="card-foot">
            <span class="meta">借用单号 #{{ item.id }}</span>
            <div class="actions">
              <button
                v-if="item.canCancel"
                type="button"
                class="danger small"
                :disabled="cancellingId === item.id"
                @click="cancelBorrow(item)"
              >
                {{ cancellingId === item.id ? '取消中…' : '取消申请' }}
              </button>
              <button type="button" class="ghost small" @click="openBorrowDetail(item)">查看详情</button>
            </div>
          </div>
        </article>
      </div>
      <p v-else class="muted empty">还没有借用记录</p>
    </template>

    <div v-if="detail.visible" class="modal-mask" @click.self="closeDetail">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>{{ detail.data?.name || detail.data?.equipmentName || '设备详情' }}</h2>
            <p class="modal-sub" v-if="detail.data?.category || detail.data?.equipmentCategory">
              {{ detail.data?.category || detail.data?.equipmentCategory }}
            </p>
          </div>
          <button type="button" class="close" @click="closeDetail">×</button>
        </header>

        <p v-if="detail.error" class="alert error">{{ detail.error }}</p>
        <p v-if="detail.loading" class="muted">正在加载详情…</p>

        <template v-if="detail.data && !detail.loading">
          <div class="info-grid">
            <span>状态</span>
            <strong>{{ detail.data.statusText }}</strong>
            <span>领取地点</span>
            <strong>{{ detail.data.pickupLocation }}</strong>
            <template v-if="detail.mode === 'equipment'">
              <span>库存</span>
              <strong>
                可用 {{ detail.data.availableQty }} / 锁定 {{ detail.data.lockedQty }} /
                借出 {{ detail.data.borrowedQty }} / 维修 {{ detail.data.repairingQty }}
              </strong>
            </template>
            <template v-if="detail.mode === 'borrow'">
              <span>数量</span>
              <strong>{{ detail.data.quantity }}</strong>
              <span>审核时间</span>
              <strong>{{ formatDateTime(detail.data.reviewTime) || '—' }}</strong>
              <span v-if="detail.data.lockExpireTime">领取截止</span>
              <span v-if="detail.data.lockExpireTime">{{ formatDateTime(detail.data.lockExpireTime) }}</span>
              <span>应还时间</span>
              <strong>{{ formatDateTime(detail.data.dueTime) || '—' }}</strong>
              <span>归还时间</span>
              <strong>{{ formatDateTime(detail.data.returnTime) || '—' }}</strong>
              <template v-if="detail.data.returnRemark">
                <span>验收说明</span>
                <strong>{{ detail.data.returnRemark }}</strong>
              </template>
            </template>
          </div>

          <div v-if="detail.mode === 'equipment' && canApply" class="apply-area">
            <label class="field">
              <span>借用数量（最多 {{ detail.data.availableQty }}）</span>
              <input v-model.number="detail.quantity" type="number" min="1" :max="detail.data.availableQty" />
            </label>
            <p class="hint">审核通过后请在 24 小时内到领取地点领取，逾期将自动释放。</p>
          </div>

          <footer class="modal-foot">
            <button
              v-if="detail.mode === 'equipment' && canApply"
              type="button"
              class="primary"
              :disabled="detail.acting"
              @click="submitApply"
            >
              {{ detail.acting ? '提交中…' : '提交借用申请' }}
            </button>
            <button type="button" class="ghost" @click="closeDetail">关闭</button>
          </footer>
        </template>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import {
  applyEquipmentBorrow,
  cancelEquipmentBorrow,
  getEquipments,
  getEquipmentBorrowDetail,
  getMyEquipmentBorrows
} from '../api/equipment'

defineProps({
  backTo: { type: String, default: '/student' }
})

const tab = ref('catalog')
const equipments = ref([])
const myBorrows = ref([])
const categoryOptions = ref([])
const loading = ref(false)
const loadingMine = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const filters = reactive({ category: '', keyword: '' })
const myFilter = ref('')
const cancellingId = ref(null)

const detail = reactive({
  visible: false,
  mode: 'equipment',
  loading: false,
  data: null,
  error: '',
  acting: false,
  quantity: 1
})

const canApply = computed(() => {
  const data = detail.data
  return Boolean(
    data &&
      data.status === 'OPEN' &&
      Number(data.availableQty) > 0
  )
})

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function switchTab(value) {
  tab.value = value
  if (value === 'mine') {
    loadMine()
  }
}

async function loadEquipments() {
  errorMessage.value = ''
  loading.value = true
  try {
    const params = {}
    if (filters.category) params.category = filters.category
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    const body = await getEquipments(params)
    equipments.value = body.data || []
    const merged = new Set(categoryOptions.value)
    equipments.value.forEach((item) => merged.add(item.category))
    categoryOptions.value = [...merged].sort()
  } catch (error) {
    equipments.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function loadMine() {
  errorMessage.value = ''
  loadingMine.value = true
  try {
    const params = {}
    if (myFilter.value) params.status = myFilter.value
    const body = await getMyEquipmentBorrows(params)
    myBorrows.value = body.data || []
  } catch (error) {
    myBorrows.value = []
    errorMessage.value = error.message
  } finally {
    loadingMine.value = false
  }
}

function openDetail(item) {
  detail.visible = true
  detail.mode = 'equipment'
  detail.loading = false
  detail.error = ''
  detail.data = item
  detail.quantity = 1
}

async function openBorrowDetail(item) {
  detail.visible = true
  detail.mode = 'borrow'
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
  if (detail.acting) return
  detail.visible = false
}

async function submitApply() {
  if (detail.acting || !detail.data) return
  const quantity = Number(detail.quantity)
  if (!Number.isInteger(quantity) || quantity < 1) {
    detail.error = '请输入至少为 1 的借用数量'
    return
  }
  if (quantity > detail.data.availableQty) {
    detail.error = '借用数量不能超过当前可用数量'
    return
  }
  detail.acting = true
  detail.error = ''
  try {
    const body = await applyEquipmentBorrow(detail.data.id, { quantity })
    successMessage.value = body.message || '借用申请已提交'
    detail.visible = false
    myFilter.value = ''
    await Promise.all([loadEquipments(), loadMine()])
    tab.value = 'mine'
  } catch (error) {
    detail.error = error.message
  } finally {
    detail.acting = false
  }
}

async function cancelBorrow(item) {
  if (cancellingId.value) return
  if (!window.confirm('确认取消这条借用申请吗？取消后不可恢复。')) return
  cancellingId.value = item.id
  errorMessage.value = ''
  try {
    const body = await cancelEquipmentBorrow(item.id)
    successMessage.value = body.message || '已取消'
    await Promise.all([loadEquipments(), loadMine()])
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    cancellingId.value = null
  }
}

onMounted(() => {
  loadEquipments()
  loadMine()
})
</script>

<style scoped>
.equipment-page {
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

.tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 16px;
}

.tabs button {
  height: 36px;
  padding: 0 18px;
  border: 1px solid var(--color-border);
  border-radius: 18px;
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
  min-width: 200px;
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

.small {
  height: 32px;
  padding: 0 12px;
}

.equipment-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(290px, 1fr));
  gap: 14px;
}

.equipment-card,
.borrow-card {
  display: flex;
  flex-direction: column;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.equipment-card:hover,
.borrow-card:hover {
  border-color: var(--color-primary);
  box-shadow: 0 6px 18px rgba(47, 111, 237, 0.08);
}

.borrow-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 10px;
  flex-wrap: wrap;
}

.actions {
  display: flex;
  gap: 8px;
}

.meta {
  margin: 0 0 6px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.stock {
  margin: 0 0 6px;
  font-size: 14px;
}

.stock strong {
  color: var(--color-primary);
  font-size: 16px;
}

.status {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
  white-space: nowrap;
}

.status.open,
.status.returned {
  background: #e9f7ef;
  color: #1e7e45;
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

.status.paused,
.status.rejected,
.status.expired {
  background: #fdecec;
  color: #c0392b;
}

.status.cancelled {
  background: #f2f3f5;
  color: #8b929c;
}

.overdue {
  margin: 0 0 8px;
  padding: 6px 10px;
  border-radius: 6px;
  background: #fdecec;
  color: #c0392b;
  font-size: 12px;
  font-weight: 600;
}

.timeline {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  margin: 2px 0 4px;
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
  max-width: 560px;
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

.apply-area {
  margin-top: 14px;
}

.apply-area .field input {
  width: 180px;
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
  .equipment-grid {
    grid-template-columns: 1fr;
  }

  .filters {
    flex-direction: column;
    align-items: stretch;
  }

  .filters .field input,
  .filters .field select,
  .filters button {
    width: 100%;
  }

  .apply-area .field input {
    width: 100%;
  }

  .modal-foot button {
    flex: 1;
  }
}
</style>
