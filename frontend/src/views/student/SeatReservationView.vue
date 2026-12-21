<template>
  <StudentLayout>
    <section class="seat-page">
      <header class="page-head">
        <div>
          <h1>自习座位预约</h1>
          <p class="subtitle">按楼栋 → 房间 → 日期 → 时段选择座位，座位状态来自后端真实占用记录</p>
        </div>
        <router-link class="link" to="/student/reservations">我的预约 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">
        {{ successMessage }}
        <router-link to="/student/reservations">查看我的预约</router-link>
      </p>

      <section class="step">
        <h2><span class="step-no">1</span>选择楼栋</h2>
        <div class="chip-row">
          <button
            v-for="item in buildings"
            :key="item.id"
            type="button"
            class="chip"
            :class="{ active: item.id === buildingId }"
            @click="selectBuilding(item.id)"
          >
            {{ item.name }}
            <small>{{ item.studyRoomCount || 0 }} 间自习室</small>
          </button>
          <span v-if="!buildings.length && !loading" class="muted">暂无开放楼栋</span>
        </div>
      </section>

      <section class="step">
        <h2><span class="step-no">2</span>选择房间</h2>
        <div class="chip-row">
          <button
            v-for="item in rooms"
            :key="item.id"
            type="button"
            class="chip room"
            :class="{ active: item.id === roomId }"
            @click="selectRoom(item.id)"
          >
            <strong>{{ item.roomName }}</strong>
            <small>{{ item.floorNo }} 层 · 可容纳 {{ item.capacity }} 人</small>
          </button>
          <span v-if="!rooms.length && buildingId && !loading" class="muted">
            该楼栋暂无可预约的自习室
          </span>
        </div>
      </section>

      <section class="step">
        <h2><span class="step-no">3</span>选择日期与时段</h2>
        <div class="schedule">
          <label class="field">
            <span>日期</span>
            <input v-model="date" type="date" :min="minDate" :max="maxDate" @change="onScheduleChange" />
          </label>
          <label class="field">
            <span>开始时间</span>
            <select v-model="startTime" @change="onStartChange">
              <option v-for="t in timeOptions" :key="t" :value="t">{{ t }}</option>
            </select>
          </label>
          <label class="field">
            <span>结束时间</span>
            <select v-model="endTime" @change="onScheduleChange">
              <option v-for="t in endOptions" :key="t" :value="t">{{ t }}</option>
            </select>
          </label>
          <p class="rule-hint">
            时间槽 {{ rules.slotMinutes }} 分钟，单次最长 {{ rules.maxMinutes }} 分钟，
            每日最多 {{ rules.dailyLimit }} 次，可提前 {{ rules.advanceDays }} 天预约。
          </p>
        </div>
      </section>

      <section class="step">
        <h2><span class="step-no">4</span>选择座位</h2>

        <div v-if="loading" class="muted">正在加载座位…</div>
        <template v-else-if="panel && panel.seats.length">
          <div class="legend">
            <span><i class="swatch available"></i>可预约</span>
            <span><i class="swatch occupied"></i>所选时段已占用</span>
            <span><i class="swatch disabled"></i>不可用（停用或房间未开放）</span>
            <span><i class="swatch selected"></i>已选中</span>
          </div>

          <div class="seat-scroll">
            <div
              class="seat-grid"
              :style="{ gridTemplateColumns: `repeat(${panel.maxCol}, 40px)` }"
            >
              <button
                v-for="seat in panel.seats"
                :key="seat.id"
                type="button"
                class="seat"
                :class="[seat.status.toLowerCase(), { selected: selectedSeat && selectedSeat.id === seat.id }]"
                :style="{ gridColumn: seat.colNo, gridRow: seat.rowNo }"
                :disabled="seat.status !== 'AVAILABLE'"
                :title="`${seat.seatLabel}（${statusLabel(seat.status)}）`"
                @click="selectSeat(seat)"
              >
                {{ shortLabel(seat) }}
              </button>
            </div>
          </div>

          <div class="panel-meta">
            <span>{{ panel.room.buildingName }} · {{ panel.room.roomName }}</span>
            <span>{{ panel.date }} {{ panel.startTime }}-{{ panel.endTime }}</span>
          </div>
        </template>
        <p v-else class="muted">请选择房间和时段后查看座位。</p>
      </section>

      <section v-if="selectedSeat" class="confirm">
        <div class="confirm-info">
          <strong>{{ panel?.room?.buildingName }} {{ panel?.room?.roomName }} · {{ selectedSeat.seatLabel }}</strong>
          <span>{{ date }} {{ startTime }}-{{ endTime }}</span>
        </div>
        <button type="button" class="primary" :disabled="submitting" @click="submit">
          {{ submitting ? '提交中…' : '确认预约' }}
        </button>
      </section>
    </section>
  </StudentLayout>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import StudentLayout from '../../layouts/StudentLayout.vue'
import {
  createSeatReservation,
  getBuildings,
  getRooms,
  getSeatPanel,
  getSeatRules
} from '../../api/seat'

const pad = (n) => String(n).padStart(2, '0')

function todayString() {
  const now = new Date()
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

function addDays(dateStr, days) {
  const [y, m, d] = dateStr.split('-').map(Number)
  const dt = new Date(y, m - 1, d)
  dt.setDate(dt.getDate() + days)
  return `${dt.getFullYear()}-${pad(dt.getMonth() + 1)}-${pad(dt.getDate())}`
}

function formatMinutes(minutes) {
  return `${pad(Math.floor(minutes / 60))}:${pad(minutes % 60)}`
}

function toMinutes(time) {
  const [h, m] = time.split(':').map(Number)
  return h * 60 + m
}

const buildings = ref([])
const buildingId = ref(null)
const rooms = ref([])
const roomId = ref(null)
const rules = ref({ slotMinutes: 30, maxMinutes: 240, advanceDays: 7, dailyLimit: 3 })
const date = ref(todayString())
const startTime = ref('09:00')
const endTime = ref('11:00')
const panel = ref(null)
const selectedSeat = ref(null)
const loading = ref(false)
const submitting = ref(false)
const errorMessage = ref('')
const successMessage = ref('')

const minDate = computed(() => todayString())
const maxDate = computed(() => addDays(todayString(), rules.value.advanceDays))

const timeOptions = computed(() => {
  const step = rules.value.slotMinutes || 30
  const list = []
  for (let m = 0; m < 24 * 60; m += step) {
    list.push(formatMinutes(m))
  }
  return list
})

const endOptions = computed(() => {
  const step = rules.value.slotMinutes || 30
  const start = toMinutes(startTime.value)
  const limit = rules.value.maxMinutes || 240
  return timeOptions.value.filter((t) => {
    const m = toMinutes(t)
    return m > start && m - start <= limit && m <= 24 * 60 - step
  })
})

const statusLabel = (status) => {
  const map = { AVAILABLE: '可预约', OCCUPIED: '已被占用', DISABLED: '不可用' }
  return map[status] || status
}

function shortLabel(seat) {
  const parts = String(seat.seatLabel || '').split('-')
  return parts.length > 1 ? parts[1] : seat.seatLabel
}

function clearMessages() {
  errorMessage.value = ''
  successMessage.value = ''
}

/** 首次进入时把开始时间对齐到当前时刻之后的下一个时间槽，避免一进来就提示时间已过 */
function applyDefaultSchedule() {
  const step = rules.value.slotMinutes || 30
  const now = new Date()
  const minutesNow = now.getHours() * 60 + now.getMinutes()
  let start = Math.ceil((minutesNow + 1) / step) * step
  if (start > 24 * 60 - 2 * step) {
    date.value = addDays(todayString(), 1)
    start = 9 * 60
  }
  startTime.value = formatMinutes(start)
  endTime.value = formatMinutes(Math.min(start + 120, 24 * 60 - step))
}

async function loadPanel() {
  if (!roomId.value || !date.value || !startTime.value || !endTime.value) {
    panel.value = null
    return
  }
  if (toMinutes(endTime.value) <= toMinutes(startTime.value)) {
    panel.value = null
    return
  }
  loading.value = true
  selectedSeat.value = null
  try {
    const body = await getSeatPanel({
      roomId: roomId.value,
      date: date.value,
      startTime: startTime.value,
      endTime: endTime.value
    })
    panel.value = body.data
  } catch (error) {
    panel.value = null
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function loadRooms() {
  if (!buildingId.value) {
    rooms.value = []
    roomId.value = null
    panel.value = null
    return
  }
  try {
    const body = await getRooms({ buildingId: buildingId.value, roomType: 'STUDY', status: 'OPEN' })
    rooms.value = body.data
    roomId.value = rooms.value.length ? rooms.value[0].id : null
    if (roomId.value) {
      await loadPanel()
    } else {
      panel.value = null
    }
  } catch (error) {
    rooms.value = []
    roomId.value = null
    errorMessage.value = error.message
  }
}

async function selectBuilding(id) {
  if (buildingId.value === id) return
  clearMessages()
  buildingId.value = id
  await loadRooms()
}

async function selectRoom(id) {
  if (roomId.value === id) return
  clearMessages()
  roomId.value = id
  await loadPanel()
}

async function onScheduleChange() {
  clearMessages()
  await loadPanel()
}

async function onStartChange() {
  clearMessages()
  if (toMinutes(endTime.value) <= toMinutes(startTime.value)) {
    const step = rules.value.slotMinutes || 30
    endTime.value = formatMinutes(toMinutes(startTime.value) + step)
  }
  await loadPanel()
}

function selectSeat(seat) {
  if (seat.status !== 'AVAILABLE') return
  selectedSeat.value = selectedSeat.value && selectedSeat.value.id === seat.id ? null : seat
  clearMessages()
}

async function submit() {
  if (!selectedSeat.value) return
  clearMessages()
  submitting.value = true
  try {
    const body = await createSeatReservation({
      seatId: selectedSeat.value.id,
      reserveDate: date.value,
      startTime: startTime.value,
      endTime: endTime.value
    })
    const data = body.data
    successMessage.value = `预约成功：${data.buildingName} ${data.roomName} ${data.seatLabel}，${data.reserveDate} ${data.startTime}-${data.endTime}`
    selectedSeat.value = null
    await loadPanel()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  loading.value = true
  try {
    const [ruleBody, buildingBody] = await Promise.all([getSeatRules(), getBuildings()])
    rules.value = { ...rules.value, ...ruleBody.data }
    applyDefaultSchedule()
    buildings.value = buildingBody.data
    if (buildings.value.length) {
      buildingId.value = buildings.value[0].id
      await loadRooms()
    }
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.seat-page {
  max-width: 960px;
  padding-bottom: 90px;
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

.alert a {
  margin-left: 8px;
  color: inherit;
  text-decoration: underline;
}

.step {
  margin-bottom: 20px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.step h2 {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 0 14px;
  font-size: 15px;
}

.step-no {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: #e8f0fe;
  color: var(--color-primary);
  font-size: 12px;
}

.chip-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.chip {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  padding: 10px 16px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  color: var(--color-text);
  font-size: 14px;
}

.chip small {
  color: var(--color-text-weak);
  font-size: 12px;
}

.chip.active {
  border-color: var(--color-primary);
  background: #f0f5ff;
  color: var(--color-primary);
}

.chip.room strong {
  font-weight: 600;
}

.schedule {
  display: flex;
  flex-wrap: wrap;
  gap: 14px 18px;
  align-items: flex-end;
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
  min-width: 140px;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  font-size: 14px;
  color: var(--color-text);
}

.rule-hint {
  flex-basis: 100%;
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
}

.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin-bottom: 14px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.legend span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.swatch {
  width: 14px;
  height: 14px;
  border-radius: 4px;
  display: inline-block;
  border: 1px solid var(--color-border);
}

.swatch.available {
  background: #fff;
  border-color: #9dbcf5;
}

.swatch.occupied {
  background: #e3e6eb;
  border-color: #cfd4db;
}

.swatch.disabled {
  background: #f4f5f7;
  border-color: #e5e7eb;
}

.swatch.selected {
  background: var(--color-primary);
  border-color: var(--color-primary);
}

.seat-scroll {
  overflow-x: auto;
  padding: 6px 2px 12px;
}

.seat-grid {
  display: grid;
  gap: 8px;
  width: max-content;
  margin: 0 auto;
}

.seat {
  width: 40px;
  height: 40px;
  padding: 0;
  border: 1px solid #9dbcf5;
  border-radius: 8px;
  background: #fff;
  color: var(--color-text);
  font-size: 11px;
}

.seat.available:hover {
  border-color: var(--color-primary);
  background: #f0f5ff;
}

.seat.occupied {
  border-color: #cfd4db;
  background: #e3e6eb;
  color: #8b929c;
  cursor: not-allowed;
}

.seat.disabled {
  border-color: #e5e7eb;
  background: #f4f5f7;
  color: #b8bdc5;
  cursor: not-allowed;
}

.seat.selected {
  border-color: var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

.panel-meta {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 8px;
  margin-top: 10px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.confirm {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 20px;
  background: #fff;
  border-top: 1px solid var(--color-border);
  box-shadow: 0 -4px 16px rgba(31, 35, 41, 0.06);
}

.confirm-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 13px;
}

.confirm-info span {
  color: var(--color-text-weak);
  font-size: 12px;
}

.primary {
  height: 40px;
  padding: 0 22px;
  border: none;
  border-radius: 8px;
  background: var(--color-primary);
  color: #fff;
  font-size: 14px;
}

.primary:disabled {
  opacity: 0.6;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}
</style>
