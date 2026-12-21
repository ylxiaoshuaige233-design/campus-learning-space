<template>
  <TeacherLayout>
    <section class="room-page">
      <header class="page-head">
        <div>
          <h1>教室预约</h1>
          <p class="subtitle">查询开放研讨室与空闲教室，提交申请后由管理员审核</p>
        </div>
        <router-link class="link" to="/teacher">返回教师端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <section class="panel">
        <div class="panel-head">
          <strong>查询空闲教室</strong>
          <span class="tip">不选择日期和时间时，展示全部开放研讨室与教室</span>
        </div>

        <div class="filters">
          <label class="field">
            <span>日期</span>
            <input v-model="queryForm.date" type="date" :min="today" :max="maxDate" />
          </label>
          <label class="field">
            <span>开始时间</span>
            <select v-model="queryForm.startTime">
              <option value="">不限</option>
              <option v-for="time in START_OPTIONS" :key="time" :value="time">{{ time }}</option>
            </select>
          </label>
          <label class="field">
            <span>结束时间</span>
            <select v-model="queryForm.endTime">
              <option value="">不限</option>
              <option v-for="time in END_OPTIONS" :key="time" :value="time">{{ time }}</option>
            </select>
          </label>
          <label class="field">
            <span>人数</span>
            <input v-model.number="queryForm.peopleCount" type="number" min="1" placeholder="不限" />
          </label>
          <label class="field">
            <span>楼栋</span>
            <select v-model="queryForm.buildingId">
              <option value="">全部楼栋</option>
              <option v-for="building in buildings" :key="building.id" :value="building.id">
                {{ building.name }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>房间类型</span>
            <select v-model="queryForm.roomType">
              <option value="">全部类型</option>
              <option value="SEMINAR">研讨室</option>
              <option value="CLASSROOM">教室</option>
            </select>
          </label>
          <label class="field grow">
            <span>设备关键词</span>
            <input v-model="queryForm.keyword" type="text" placeholder="如：投影仪、白板" />
          </label>
          <div class="filter-actions">
            <button type="button" class="primary" :disabled="loadingRooms" @click="loadRooms">
              {{ loadingRooms ? '查询中…' : '查询空闲教室' }}
            </button>
            <button type="button" class="ghost" :disabled="loadingRooms" @click="resetQuery">重置</button>
          </div>
        </div>

        <p v-if="loadingRooms" class="muted">正在加载房间…</p>
        <div v-else-if="rooms.length" class="room-grid">
          <article v-for="room in rooms" :key="room.id" class="room-card">
            <div class="room-head">
              <strong>{{ room.roomName }}</strong>
              <span class="type" :class="room.roomType.toLowerCase()">{{ roomTypeText(room.roomType) }}</span>
            </div>
            <p class="meta">{{ room.buildingName }} · {{ room.floorNo }} 层</p>
            <p class="meta">容量 {{ room.capacity }} 人</p>
            <p class="equipment">{{ room.equipmentDesc || '暂无设备说明' }}</p>
            <button type="button" class="primary block" @click="openBooking(room)">预约该房间</button>
          </article>
        </div>
        <p v-else class="muted empty">没有符合条件的房间，请调整筛选条件</p>
      </section>

      <section class="panel">
        <div class="panel-head">
          <strong>我的预约</strong>
          <div class="mine-actions">
            <select v-model="mineStatus" @change="loadMine">
              <option value="">全部状态</option>
              <option value="PENDING">待审核</option>
              <option value="APPROVED">已通过</option>
              <option value="REJECTED">已驳回</option>
              <option value="CANCELLED">已取消</option>
              <option value="FINISHED">已结束</option>
            </select>
            <button type="button" class="ghost small" :disabled="loadingMine" @click="loadMine">
              {{ loadingMine ? '刷新中…' : '刷新' }}
            </button>
          </div>
        </div>

        <p v-if="loadingMine" class="muted">正在加载预约记录…</p>
        <div v-else-if="reservations.length" class="reservation-list">
          <article v-for="item in reservations" :key="item.id" class="reservation-card">
            <div class="reservation-head">
              <strong>{{ item.roomName }}</strong>
              <span class="status" :class="item.status.toLowerCase()">{{ item.statusText }}</span>
            </div>
            <p class="meta">{{ item.buildingName }} · {{ roomTypeText(item.roomType) }}</p>
            <p class="time">{{ item.reserveDate }} {{ toHHmm(item.startTime) }} - {{ toHHmm(item.endTime) }}</p>
            <p class="meta">人数 {{ item.peopleCount }} · {{ item.purpose }}</p>
            <p v-if="item.reviewerName" class="meta">
              审核人 {{ item.reviewerName }} · {{ formatDateTime(item.reviewTime) }}
            </p>
            <p v-if="item.status === 'PENDING'" class="hint pending-hint">
              待审核申请不占用教室，管理员通过后才会生效
            </p>
            <p v-if="item.rejectReason" class="reject">驳回原因：{{ item.rejectReason }}</p>
            <div class="card-actions">
              <button
                v-if="item.canCancel"
                type="button"
                class="danger"
                :disabled="actingId === item.id"
                @click="cancelReservation(item)"
              >
                {{ actingId === item.id ? '取消中…' : '取消预约' }}
              </button>
            </div>
          </article>
        </div>
        <p v-else class="muted empty">暂无预约记录</p>
      </section>
    </section>

    <div v-if="booking.visible" class="modal-mask" @click.self="closeBooking">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>提交教室预约</h2>
            <p class="modal-sub">{{ booking.room.buildingName }} · {{ booking.room.roomName }}</p>
          </div>
          <button type="button" class="close" @click="closeBooking">×</button>
        </header>

        <p v-if="booking.error" class="alert error">{{ booking.error }}</p>

        <div class="modal-body">
          <div class="modal-grid">
            <label class="field">
              <span>预约日期</span>
              <input v-model="booking.date" type="date" :min="today" :max="maxDate" />
            </label>
            <label class="field">
              <span>开始时间</span>
              <select v-model="booking.startTime">
                <option v-for="time in START_OPTIONS" :key="time" :value="time">{{ time }}</option>
              </select>
            </label>
            <label class="field">
              <span>结束时间</span>
              <select v-model="booking.endTime">
                <option v-for="time in END_OPTIONS" :key="time" :value="time">{{ time }}</option>
              </select>
            </label>
            <label class="field">
              <span>使用人数（不超过 {{ booking.room.capacity }} 人）</span>
              <input v-model.number="booking.peopleCount" type="number" min="1" :max="booking.room.capacity" />
            </label>
          </div>
          <label class="field">
            <span>用途</span>
            <textarea v-model="booking.purpose" rows="3" maxlength="255" placeholder="如：课程小组研讨"></textarea>
          </label>
          <p class="rule-tip">时间粒度 30 分钟，可预约 08:00–22:00，单次最长 4 小时，最多提前 7 天。</p>
        </div>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="submitting" @click="closeBooking">取消</button>
          <button type="button" class="primary" :disabled="submitting" @click="submitBooking">
            {{ submitting ? '提交中…' : '提交申请' }}
          </button>
        </footer>
      </div>
    </div>
  </TeacherLayout>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import TeacherLayout from '../../layouts/TeacherLayout.vue'
import { getBuildings } from '../../api/seat'
import {
  cancelRoomReservation,
  createRoomReservation,
  getAvailableRooms,
  getMyRoomReservations
} from '../../api/roomReservation'

const START_OPTIONS = []
const END_OPTIONS = []
for (let minutes = 8 * 60; minutes <= 22 * 60; minutes += 30) {
  const text = `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`
  if (minutes < 22 * 60) START_OPTIONS.push(text)
  if (minutes > 8 * 60) END_OPTIONS.push(text)
}

const ROOM_TYPE_TEXTS = { SEMINAR: '研讨室', CLASSROOM: '教室' }

const rooms = ref([])
const reservations = ref([])
const buildings = ref([])
const loadingRooms = ref(false)
const loadingMine = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const mineStatus = ref('')
const actingId = ref(null)
const submitting = ref(false)

const queryForm = reactive({
  date: '',
  startTime: '',
  endTime: '',
  peopleCount: '',
  buildingId: '',
  roomType: '',
  keyword: ''
})

const booking = reactive({
  visible: false,
  room: null,
  date: '',
  startTime: '08:00',
  endTime: '10:00',
  peopleCount: 1,
  purpose: '',
  error: ''
})

const today = computed(() => toISODate(new Date()))
const maxDate = computed(() => {
  const date = new Date()
  date.setDate(date.getDate() + 7)
  return toISODate(date)
})

function toISODate(date) {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function toHHmm(value) {
  return value ? value.slice(0, 5) : ''
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function roomTypeText(type) {
  return ROOM_TYPE_TEXTS[type] || type
}

function minutesOf(time) {
  const [hour, minute] = time.split(':').map(Number)
  return hour * 60 + minute
}

function timeOf(minutes) {
  return `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`
}

function defaultStartTime() {
  const now = new Date()
  const current = now.getHours() * 60 + now.getMinutes()
  let minutes = Math.ceil(current / 30) * 30
  if (minutes < 8 * 60) minutes = 8 * 60
  if (minutes > 21 * 60 + 30) minutes = 21 * 60 + 30
  return timeOf(minutes)
}

function buildQueryParams() {
  const params = {}
  if (queryForm.date) params.reserveDate = queryForm.date
  if (queryForm.startTime) params.startTime = queryForm.startTime
  if (queryForm.endTime) params.endTime = queryForm.endTime
  if (queryForm.peopleCount !== '' && queryForm.peopleCount != null) params.peopleCount = queryForm.peopleCount
  if (queryForm.buildingId !== '') params.buildingId = queryForm.buildingId
  if (queryForm.roomType) params.roomType = queryForm.roomType
  if (queryForm.keyword.trim()) params.keyword = queryForm.keyword.trim()
  return params
}

async function loadRooms() {
  errorMessage.value = ''
  const hasDate = !!queryForm.date
  const hasStart = !!queryForm.startTime
  const hasEnd = !!queryForm.endTime
  if ((hasDate || hasStart || hasEnd) && !(hasDate && hasStart && hasEnd)) {
    errorMessage.value = '按时间段查询时，请同时选择日期、开始时间和结束时间'
    return
  }
  if (hasStart && hasEnd && minutesOf(queryForm.endTime) <= minutesOf(queryForm.startTime)) {
    errorMessage.value = '结束时间必须晚于开始时间'
    return
  }

  loadingRooms.value = true
  try {
    const body = await getAvailableRooms(buildQueryParams())
    rooms.value = body.data || []
  } catch (error) {
    rooms.value = []
    errorMessage.value = error.message
  } finally {
    loadingRooms.value = false
  }
}

function resetQuery() {
  queryForm.date = ''
  queryForm.startTime = ''
  queryForm.endTime = ''
  queryForm.peopleCount = ''
  queryForm.buildingId = ''
  queryForm.roomType = ''
  queryForm.keyword = ''
  loadRooms()
}

async function loadMine() {
  loadingMine.value = true
  try {
    const params = {}
    if (mineStatus.value) params.status = mineStatus.value
    const body = await getMyRoomReservations(params)
    reservations.value = body.data || []
  } catch (error) {
    reservations.value = []
    errorMessage.value = error.message
  } finally {
    loadingMine.value = false
  }
}

async function loadBuildings() {
  try {
    const body = await getBuildings()
    buildings.value = body.data || []
  } catch (error) {
    buildings.value = []
  }
}

function openBooking(room) {
  const start = queryForm.startTime || defaultStartTime()
  const startMinutes = minutesOf(start)
  const endMinutes = Math.min(startMinutes + 120, 22 * 60)
  booking.visible = true
  booking.room = room
  booking.date = queryForm.date || today.value
  booking.startTime = start
  booking.endTime = timeOf(endMinutes)
  booking.peopleCount = queryForm.peopleCount || 1
  booking.purpose = ''
  booking.error = ''
}

function closeBooking() {
  if (submitting.value) return
  booking.visible = false
}

async function submitBooking() {
  if (submitting.value) return
  booking.error = ''
  if (!booking.date) {
    booking.error = '请选择预约日期'
    return
  }
  if (!booking.startTime || !booking.endTime) {
    booking.error = '请选择开始时间和结束时间'
    return
  }
  if (minutesOf(booking.endTime) <= minutesOf(booking.startTime)) {
    booking.error = '结束时间必须晚于开始时间'
    return
  }
  if (minutesOf(booking.endTime) - minutesOf(booking.startTime) > 240) {
    booking.error = '单次预约不能超过 4 小时'
    return
  }
  if (!booking.peopleCount || booking.peopleCount < 1) {
    booking.error = '使用人数至少为 1'
    return
  }
  if (booking.peopleCount > booking.room.capacity) {
    booking.error = `使用人数不能超过房间容量 ${booking.room.capacity} 人`
    return
  }
  if (!booking.purpose.trim()) {
    booking.error = '请填写用途'
    return
  }

  submitting.value = true
  try {
    const body = await createRoomReservation({
      roomId: booking.room.id,
      reserveDate: booking.date,
      startTime: booking.startTime,
      endTime: booking.endTime,
      peopleCount: booking.peopleCount,
      purpose: booking.purpose.trim()
    })
    successMessage.value = body.message || '申请已提交，等待管理员审核'
    booking.visible = false
    await Promise.all([loadMine(), loadRooms()])
  } catch (error) {
    booking.error = error.message
  } finally {
    submitting.value = false
  }
}

async function cancelReservation(item) {
  if (actingId.value) return
  const confirmed = window.confirm(
    `确认取消 ${item.reserveDate} ${toHHmm(item.startTime)}-${toHHmm(item.endTime)} 的教室预约吗？`
  )
  if (!confirmed) return
  actingId.value = item.id
  errorMessage.value = ''
  successMessage.value = ''
  try {
    const body = await cancelRoomReservation(item.id)
    successMessage.value = body.message || '已取消预约'
    await Promise.all([loadMine(), loadRooms()])
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    actingId.value = null
  }
}

onMounted(() => {
  loadBuildings()
  loadRooms()
  loadMine()
})
</script>

<style scoped>
.room-page {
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

.panel {
  margin-bottom: 20px;
  padding: 18px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fff;
}

.panel-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 14px;
}

.panel-head strong {
  font-size: 15px;
}

.tip {
  color: var(--color-text-weak);
  font-size: 12px;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
  padding: 14px;
  margin-bottom: 16px;
  border-radius: 10px;
  background: #f8fafc;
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
  height: 38px;
  min-width: 132px;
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

.filter-actions {
  display: flex;
  gap: 8px;
  margin-left: auto;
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

.primary:hover:not(:disabled) {
  background: var(--color-primary-dark);
}

.ghost {
  border: 1px solid var(--color-border);
  background: #fff;
  color: var(--color-text);
}

.ghost.small {
  height: 34px;
  padding: 0 12px;
}

.danger {
  border: 1px solid #e8b4ae;
  background: #fff;
  color: #c0392b;
}

.block {
  width: 100%;
  margin-top: 12px;
}

.room-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(230px, 1fr));
  gap: 14px;
}

.room-card {
  display: flex;
  flex-direction: column;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.room-card:hover {
  border-color: var(--color-primary);
  box-shadow: 0 6px 18px rgba(47, 111, 237, 0.08);
}

.room-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.type {
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
}

.type.seminar {
  background: #e8f0fe;
  color: var(--color-primary);
}

.type.classroom {
  background: #fdf1e3;
  color: #b7791f;
}

.meta {
  margin: 0 0 6px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.equipment {
  margin: 0 0 8px;
  color: var(--color-text);
  font-size: 13px;
  line-height: 1.5;
  flex: 1;
}

.mine-actions {
  display: flex;
  gap: 8px;
}

.mine-actions select {
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 13px;
}

.reservation-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 14px;
}

.reservation-card {
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.reservation-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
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

.time {
  margin: 0 0 6px;
  font-size: 14px;
}

.hint {
  margin: 8px 0 0;
  padding: 8px 10px;
  border-radius: 8px;
  background: #fff8e8;
  color: #a16a14;
  font-size: 12px;
  line-height: 1.5;
}

.reject {
  margin: 8px 0 0;
  padding: 8px 10px;
  border-radius: 8px;
  background: #fdecec;
  color: #c0392b;
  font-size: 12px;
  line-height: 1.5;
}

.card-actions {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}

.empty {
  padding: 32px 0;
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

.modal-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.modal-grid .field input,
.modal-grid .field select {
  width: 100%;
}

.modal-body .field textarea {
  width: 100%;
}

.rule-tip {
  margin: 10px 0 0;
  color: var(--color-text-weak);
  font-size: 12px;
  line-height: 1.6;
}

.modal-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
}

@media (max-width: 640px) {
  .panel {
    padding: 14px;
  }

  .filter-actions {
    width: 100%;
    margin-left: 0;
  }

  .filter-actions button {
    flex: 1;
  }

  .reservation-list {
    grid-template-columns: 1fr;
  }

  .modal-grid {
    grid-template-columns: 1fr;
  }

  .modal-foot button {
    flex: 1;
  }
}
</style>
