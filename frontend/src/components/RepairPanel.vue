<template>
  <section class="repair-page">
    <header class="page-head">
      <div>
        <h1>设施报修</h1>
        <p class="subtitle">提交房间、座位或设备问题，跟踪维修进度与处理结果</p>
      </div>
      <router-link class="link" :to="backTo">返回 →</router-link>
    </header>

    <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
    <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

    <section class="summary-grid">
      <article class="summary-card">
        <span class="label">待受理</span>
        <strong>{{ counts.PENDING }}</strong>
        <small>等待管理员受理</small>
      </article>
      <article class="summary-card">
        <span class="label">处理中</span>
        <strong>{{ counts.PROCESSING }}</strong>
        <small>管理员正在维修</small>
      </article>
      <article class="summary-card">
        <span class="label">已完成</span>
        <strong>{{ counts.DONE }}</strong>
        <small>等待关闭归档</small>
      </article>
      <article class="summary-card">
        <span class="label">已关闭</span>
        <strong>{{ counts.CLOSED }}</strong>
        <small>处理结束的工单</small>
      </article>
    </section>

    <div class="toolbar">
      <div class="tabs">
        <button
          v-for="tab in statusTabs"
          :key="tab.value"
          type="button"
          :class="{ active: statusFilter === tab.value }"
          @click="statusFilter = tab.value"
        >
          {{ tab.label }}
          <span v-if="tab.value" class="tab-count">{{ typeScopedCounts[tab.value] || 0 }}</span>
        </button>
      </div>
      <div class="toolbar-right">
        <label class="field">
          <span>对象类型</span>
          <select v-model="typeFilter">
            <option value="">全部对象</option>
            <option value="ROOM">房间</option>
            <option value="SEAT">座位</option>
            <option value="EQUIPMENT">设备</option>
          </select>
        </label>
        <button type="button" class="ghost" :disabled="loading" @click="loadAll">
          {{ loading ? '刷新中…' : '刷新' }}
        </button>
        <button type="button" class="primary" @click="openCreate">提交报修</button>
      </div>
    </div>

    <p v-if="loading" class="muted">正在加载报修记录…</p>
    <div v-else-if="filteredEvents.length" class="ticket-list">
      <article v-for="item in filteredEvents" :key="item.id" class="ticket-card">
        <div class="card-head">
          <div class="head-left">
            <span class="type-badge" :class="typeClass(item.targetType)">
              {{ item.targetTypeText }}
            </span>
            <strong class="target">{{ item.targetLabel }}</strong>
          </div>
          <span class="status" :class="statusClass(item.status)">{{ item.statusText }}</span>
        </div>

        <p class="description">{{ item.description }}</p>

        <div class="facts">
          <span>工单 #{{ item.id }}</span>
          <span>提交于 {{ formatDateTime(item.createdAt) }}</span>
          <span v-if="item.handlerName">处理人：{{ item.handlerName }}</span>
          <span v-else class="weak">尚未分配处理人</span>
        </div>

        <div class="card-foot">
          <span class="weak">最后更新 {{ formatDateTime(item.updatedAt) }}</span>
          <button type="button" class="ghost small" @click="openDetail(item)">查看详情</button>
        </div>
      </article>
    </div>
    <p v-else class="muted empty">暂无报修记录</p>

    <!-- 提交报修 -->
    <div v-if="createModal.visible" class="modal-mask" @click.self="closeCreate">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>提交报修</h2>
            <p class="modal-sub">请选择需要维修的房间、座位或设备</p>
          </div>
          <button type="button" class="close" @click="closeCreate">×</button>
        </header>

        <p v-if="createModal.error" class="alert error">{{ createModal.error }}</p>

        <div class="type-switch">
          <button
            v-for="option in targetOptions"
            :key="option.value"
            type="button"
            :class="{ active: form.targetType === option.value }"
            @click="switchTargetType(option.value)"
          >
            {{ option.label }}
          </button>
        </div>

        <div class="form-grid">
          <label v-if="form.targetType !== 'EQUIPMENT'" class="field">
            <span>楼栋</span>
            <select v-model="form.buildingId" @change="onBuildingChange">
              <option value="">请选择楼栋</option>
              <option v-for="building in buildings" :key="building.id" :value="String(building.id)">
                {{ building.name }}
              </option>
            </select>
          </label>

          <label v-if="form.targetType !== 'EQUIPMENT'" class="field">
            <span>房间</span>
            <select v-model="form.roomId" :disabled="!form.buildingId" @change="onRoomChange">
              <option value="">请选择房间</option>
              <option v-for="room in rooms" :key="room.id" :value="String(room.id)">
                {{ room.roomName }}（{{ roomTypeText(room.roomType) }}）
              </option>
            </select>
          </label>

          <label v-if="form.targetType === 'SEAT'" class="field">
            <span>座位</span>
            <select v-model="form.seatId" :disabled="!form.roomId">
              <option value="">请选择座位</option>
              <option v-for="seat in seats" :key="seat.id" :value="String(seat.id)">
                {{ seat.seatLabel }}
              </option>
            </select>
          </label>

          <label v-if="form.targetType === 'EQUIPMENT'" class="field">
            <span>设备</span>
            <select v-model="form.equipmentId">
              <option value="">请选择设备</option>
              <option v-for="equipment in equipments" :key="equipment.id" :value="String(equipment.id)">
                {{ equipment.name }}（可用 {{ equipment.availableQty }}）
              </option>
            </select>
          </label>

          <label v-if="form.targetType === 'EQUIPMENT'" class="field">
            <span>报修数量</span>
            <input v-model.number="form.quantity" type="number" min="1" :max="selectedEquipment?.totalQty || 1" />
          </label>
        </div>

        <p v-if="targetPreview" class="target-preview">报修对象：{{ targetPreview }}</p>

        <label class="field">
          <span>问题说明</span>
          <textarea
            v-model="form.description"
            rows="4"
            maxlength="1000"
            placeholder="请描述故障现象，例如：插座无电、台灯不亮、座位松动"
          ></textarea>
        </label>
        <p class="hint">已填写 {{ form.description.length }} / 1000 字</p>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="createModal.acting" @click="closeCreate">取消</button>
          <button type="button" class="primary" :disabled="createModal.acting" @click="submitCreate">
            {{ createModal.acting ? '提交中…' : '提交报修' }}
          </button>
        </footer>
      </div>
    </div>

    <!-- 报修详情 -->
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
            <span>问题说明</span>
            <strong class="pre-line">{{ detail.data.description }}</strong>
            <span>提交时间</span>
            <strong>{{ formatDateTime(detail.data.createdAt) }}</strong>
            <span>处理人</span>
            <strong>{{ detail.data.handlerName || '尚未分配' }}</strong>
            <span>最后更新</span>
            <strong>{{ formatDateTime(detail.data.updatedAt) }}</strong>
          </div>

          <section class="block">
            <h3>处理进度</h3>
            <ol class="timeline">
              <li v-for="(step, index) in detail.data.progressList" :key="step.id" :class="{ latest: index === detail.data.progressList.length - 1 }">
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

          <section v-if="detail.data.resultFeedback" class="block">
            <h3>处理结果反馈</h3>
            <p class="result-box">{{ detail.data.resultFeedback }}</p>
          </section>

          <footer class="modal-foot">
            <button type="button" class="ghost" @click="closeDetail">关闭</button>
          </footer>
        </template>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { createRepair, getMyRepairs, getRepairDetail } from '../api/repair'
import { getBuildings, getRooms, getSeatPanel } from '../api/seat'
import { getEquipments } from '../api/equipment'

defineProps({
  backTo: { type: String, default: '/student' }
})

const statusTabs = [
  { value: '', label: '全部' },
  { value: 'PENDING', label: '待受理' },
  { value: 'PROCESSING', label: '处理中' },
  { value: 'DONE', label: '已完成' },
  { value: 'CLOSED', label: '已关闭' }
]
const targetOptions = [
  { value: 'ROOM', label: '房间' },
  { value: 'SEAT', label: '座位' },
  { value: 'EQUIPMENT', label: '设备' }
]

const events = ref([])
const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const statusFilter = ref('')
const typeFilter = ref('')

const buildings = ref([])
const rooms = ref([])
const seats = ref([])
const equipments = ref([])

const createModal = reactive({ visible: false, acting: false, error: '' })
const form = reactive({
  targetType: 'ROOM',
  buildingId: '',
  roomId: '',
  seatId: '',
  equipmentId: '',
  quantity: 1,
  description: ''
})
const detail = reactive({ visible: false, loading: false, data: null, error: '' })

const counts = computed(() => {
  const result = { PENDING: 0, PROCESSING: 0, DONE: 0, CLOSED: 0 }
  events.value.forEach((item) => {
    if (result[item.status] !== undefined) result[item.status] += 1
  })
  return result
})

const typeScopedEvents = computed(() =>
  typeFilter.value ? events.value.filter((item) => item.targetType === typeFilter.value) : events.value)

const typeScopedCounts = computed(() => {
  const result = { PENDING: 0, PROCESSING: 0, DONE: 0, CLOSED: 0 }
  typeScopedEvents.value.forEach((item) => {
    if (result[item.status] !== undefined) result[item.status] += 1
  })
  return result
})

const filteredEvents = computed(() =>
  statusFilter.value
    ? typeScopedEvents.value.filter((item) => item.status === statusFilter.value)
    : typeScopedEvents.value)

const selectedEquipment = computed(() =>
  equipments.value.find((item) => String(item.id) === String(form.equipmentId)) || null)

const targetPreview = computed(() => {
  if (form.targetType === 'ROOM' && form.roomId) {
    const room = rooms.value.find((item) => String(item.id) === String(form.roomId))
    const building = buildings.value.find((item) => String(item.id) === String(form.buildingId))
    return room ? `${building?.name || ''} ${room.roomName}`.trim() : ''
  }
  if (form.targetType === 'SEAT' && form.seatId) {
    const seat = seats.value.find((item) => String(item.id) === String(form.seatId))
    const room = rooms.value.find((item) => String(item.id) === String(form.roomId))
    const building = buildings.value.find((item) => String(item.id) === String(form.buildingId))
    return seat ? `${building?.name || ''} ${room?.roomName || ''} ${seat.seatLabel}`.trim() : ''
  }
  if (form.targetType === 'EQUIPMENT' && selectedEquipment.value) {
    return `${selectedEquipment.value.name} × ${form.quantity || 1}`
  }
  return ''
})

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

function roomTypeText(type) {
  return { STUDY: '自习室', SEMINAR: '研讨室', CLASSROOM: '教室' }[type] || type
}

async function loadAll() {
  loading.value = true
  errorMessage.value = ''
  try {
    const body = await getMyRepairs({})
    events.value = body.data || []
  } catch (error) {
    events.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function ensureBuildings() {
  if (buildings.value.length) return
  const body = await getBuildings()
  buildings.value = body.data || []
}

async function ensureEquipments() {
  if (equipments.value.length) return
  const body = await getEquipments({})
  equipments.value = body.data || []
}

async function openCreate() {
  successMessage.value = ''
  createModal.visible = true
  createModal.error = ''
  form.targetType = 'ROOM'
  form.buildingId = ''
  form.roomId = ''
  form.seatId = ''
  form.equipmentId = ''
  form.quantity = 1
  form.description = ''
  rooms.value = []
  seats.value = []
  try {
    await Promise.all([ensureBuildings(), ensureEquipments()])
  } catch (error) {
    createModal.error = error.message
  }
}

function closeCreate() {
  if (createModal.acting) return
  createModal.visible = false
}

function switchTargetType(type) {
  form.targetType = type
  form.seatId = ''
  if (type !== 'EQUIPMENT') {
    form.equipmentId = ''
    form.quantity = 1
  }
}

async function onBuildingChange() {
  form.roomId = ''
  form.seatId = ''
  rooms.value = []
  seats.value = []
  if (!form.buildingId) return
  try {
    const body = await getRooms({ buildingId: form.buildingId, status: 'OPEN' })
    rooms.value = body.data || []
  } catch (error) {
    createModal.error = error.message
  }
}

async function onRoomChange() {
  form.seatId = ''
  seats.value = []
  if (!form.roomId || form.targetType !== 'SEAT') return
  try {
    const body = await getSeatPanel({ roomId: form.roomId })
    seats.value = body.data?.seats || []
  } catch (error) {
    createModal.error = error.message
  }
}

function buildPayload() {
  const description = form.description.trim()
  if (!description) throw new Error('请填写问题说明')
  if (form.targetType === 'ROOM' && !form.roomId) throw new Error('请选择房间')
  if (form.targetType === 'SEAT' && !form.seatId) throw new Error('请选择座位')
  if (form.targetType === 'EQUIPMENT' && !form.equipmentId) throw new Error('请选择设备')

  if (form.targetType === 'EQUIPMENT') {
    const quantity = Number(form.quantity)
    if (!Number.isInteger(quantity) || quantity < 1) throw new Error('设备报修数量必须大于 0')
    if (selectedEquipment.value && quantity > selectedEquipment.value.totalQty) {
      throw new Error(`设备报修数量不能超过台账总数 ${selectedEquipment.value.totalQty}`)
    }
    return {
      targetType: form.targetType,
      targetId: Number(form.equipmentId),
      quantity,
      description
    }
  }
  return {
    targetType: form.targetType,
    targetId: Number(form.targetType === 'ROOM' ? form.roomId : form.seatId),
    description
  }
}

async function submitCreate() {
  if (createModal.acting) return
  createModal.error = ''
  let payload
  try {
    payload = buildPayload()
  } catch (error) {
    createModal.error = error.message
    return
  }
  createModal.acting = true
  try {
    const body = await createRepair(payload)
    successMessage.value = body.message || '报修已提交'
    createModal.visible = false
    await loadAll()
  } catch (error) {
    createModal.error = error.message
  } finally {
    createModal.acting = false
  }
}

async function openDetail(item) {
  detail.visible = true
  detail.loading = true
  detail.data = null
  detail.error = ''
  try {
    const body = await getRepairDetail(item.id)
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

onMounted(loadAll)
</script>

<style scoped>
.repair-page {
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
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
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

.summary-card .label {
  color: var(--color-text-weak);
  font-size: 12px;
}

.summary-card strong {
  font-size: 26px;
}

.summary-card small {
  color: var(--color-text-weak);
  font-size: 12px;
}

.toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
  padding: 14px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.tabs button {
  height: 34px;
  padding: 0 14px;
  border: 1px solid var(--color-border);
  border-radius: 18px;
  background: #fff;
  color: var(--color-text);
  font-size: 13px;
}

.tabs button.active {
  border-color: var(--color-primary);
  background: #e8f0fe;
  color: var(--color-primary);
  font-weight: 600;
}

.tab-count {
  margin-left: 4px;
  color: inherit;
  opacity: 0.75;
}

.toolbar-right {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 10px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  color: var(--color-text-weak);
}

.field select,
.field input,
.field textarea {
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 14px;
  color: var(--color-text);
}

.field select,
.field input {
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

.small {
  height: 32px;
  padding: 0 12px;
}

.ticket-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.ticket-card {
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

.target {
  font-size: 14px;
}

.description {
  margin: 0 0 10px;
  color: var(--color-text);
  font-size: 14px;
  line-height: 1.6;
  word-break: break-word;
}

.facts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 12px;
  flex-wrap: wrap;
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
  max-width: 640px;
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

.type-switch {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}

.type-switch button {
  flex: 1;
  height: 36px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 13px;
}

.type-switch button.active {
  border-color: var(--color-primary);
  background: #e8f0fe;
  color: var(--color-primary);
  font-weight: 600;
}

.form-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.target-preview {
  margin: 12px 0 4px;
  padding: 8px 12px;
  border-radius: 8px;
  background: #f5f8ff;
  color: var(--color-primary);
  font-size: 13px;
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
  color: var(--color-text);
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

.modal.wide {
  max-width: 720px;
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

  .toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .toolbar-right {
    flex-direction: column;
    align-items: stretch;
  }

  .toolbar-right .field select,
  .toolbar-right button {
    width: 100%;
  }

  .form-grid {
    grid-template-columns: 1fr;
  }

  .modal-foot button {
    flex: 1;
  }

  .info-grid {
    grid-template-columns: 76px 1fr;
  }
}
</style>
