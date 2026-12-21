<template>
  <AdminLayout>
    <section class="occupancy-page">
      <header class="page-head">
        <div>
          <h1>教室占用</h1>
          <p class="subtitle">按日期查看研讨室与教室的有效占用，待审核申请不计入占用</p>
        </div>
        <router-link class="link" to="/admin">返回管理员端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>

      <div class="filters">
        <label class="field">
          <span>日期</span>
          <input v-model="date" type="date" @change="loadOccupancy" />
        </label>
        <label class="field">
          <span>楼栋</span>
          <select v-model="buildingId" @change="handleBuildingChange">
            <option value="">全部楼栋</option>
            <option v-for="building in buildings" :key="building.id" :value="building.id">
              {{ building.name }}
            </option>
          </select>
        </label>
        <label class="field">
          <span>房间</span>
          <select v-model="roomId" @change="loadOccupancy">
            <option value="">全部房间</option>
            <option v-for="room in rooms" :key="room.id" :value="room.id">
              {{ room.buildingName }} · {{ room.roomName }}
            </option>
          </select>
        </label>
        <button type="button" class="ghost" :disabled="loading" @click="loadOccupancy">
          {{ loading ? '查询中…' : '刷新' }}
        </button>
      </div>

      <div class="legend">
        <span><i class="dot course_session"></i>课程课次</span>
        <span><i class="dot room_reservation"></i>教室预约</span>
        <span><i class="dot activity"></i>学习活动</span>
      </div>

      <p v-if="loading" class="muted">正在加载占用…</p>

      <template v-else-if="occupancy">
        <p class="summary">
          {{ occupancy.date }} · 时间窗口 {{ occupancy.openTime }}–{{ occupancy.closeTime }} ·
          粒度 {{ occupancy.slotMinutes }} 分钟 · 共 {{ occupancy.rooms.length }} 个房间
        </p>

        <div v-if="rows.length" class="grid-scroll">
          <div class="grid" :style="gridStyle">
            <div class="grid-row grid-head">
              <div class="room-col">房间</div>
              <div
                v-for="col in slotColumns"
                :key="col.slotIndex"
                class="slot-col"
                :class="{ boundary: col.showLabel }"
              >
                {{ col.showLabel ? col.label : '' }}
              </div>
            </div>
            <div v-for="row in rows" :key="row.room.id" class="grid-row">
              <div class="room-col room-cell">
                <strong>{{ row.room.roomName }}</strong>
                <small>{{ row.room.buildingName }} · {{ roomTypeText(row.room.roomType) }}</small>
              </div>
              <div
                v-for="col in slotColumns"
                :key="col.slotIndex"
                class="slot-cell"
                :class="cellClass(row, col)"
                :title="cellTitle(row, col)"
              >
                {{ cellText(row, col) }}
              </div>
            </div>
          </div>
        </div>
        <p v-else class="muted empty">当天没有可展示的研讨室或教室</p>

        <section v-if="rows.length" class="details">
          <h2>当日占用明细</h2>
          <div v-for="row in rows" :key="row.room.id" class="detail-room">
            <strong>{{ row.room.buildingName }} · {{ row.room.roomName }}</strong>
            <p v-if="!row.slots.length" class="muted">当日无占用</p>
            <ul v-else>
              <li v-for="(group, index) in groupedSlots(row)" :key="index">
                <span class="dot" :class="group.sourceType.toLowerCase()"></span>
                {{ group.startTime }}–{{ group.endTime }} · {{ group.sourceLabel }}
              </li>
            </ul>
          </div>
        </section>
      </template>
    </section>
  </AdminLayout>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import AdminLayout from '../../layouts/AdminLayout.vue'
import { getBuildings, getRooms } from '../../api/seat'
import { getRoomOccupancy } from '../../api/roomReservation'

const ROOM_TYPE_TEXTS = { SEMINAR: '研讨室', CLASSROOM: '教室' }

const date = ref(toISODate(new Date()))
const buildingId = ref('')
const roomId = ref('')
const buildings = ref([])
const rooms = ref([])
const occupancy = ref(null)
const loading = ref(false)
const errorMessage = ref('')

function toISODate(value) {
  const year = value.getFullYear()
  const month = String(value.getMonth() + 1).padStart(2, '0')
  const day = String(value.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function roomTypeText(type) {
  return ROOM_TYPE_TEXTS[type] || type
}

const slotColumns = computed(() => {
  if (!occupancy.value) return []
  const columns = []
  for (let index = occupancy.value.openSlot; index < occupancy.value.closeSlot; index += 1) {
    const minutes = index * occupancy.value.slotMinutes
    columns.push({
      slotIndex: index,
      label: `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`,
      showLabel: (index - occupancy.value.openSlot) % 2 === 0
    })
  }
  return columns
})

const rows = computed(() => {
  if (!occupancy.value) return []
  return occupancy.value.rooms.map((item) => {
    const slotMap = {}
    item.slots.forEach((slot) => {
      slotMap[slot.slotIndex] = slot
    })
    return { ...item, slotMap }
  })
})

const gridStyle = computed(() => ({ '--slot-count': slotColumns.value.length }))

function cellClass(row, column) {
  const slot = row.slotMap[column.slotIndex]
  return slot ? `occupied ${slot.sourceType.toLowerCase()}` : ''
}

function cellText(row, column) {
  const slot = row.slotMap[column.slotIndex]
  if (!slot) return ''
  if (slot.sourceType === 'COURSE_SESSION') return '课'
  if (slot.sourceType === 'ROOM_RESERVATION') return '约'
  if (slot.sourceType === 'ACTIVITY') return '活'
  return '占'
}

function cellTitle(row, column) {
  const slot = row.slotMap[column.slotIndex]
  return slot ? `${slot.startTime}–${slot.endTime} · ${slot.sourceLabel}` : '空闲'
}

function groupedSlots(row) {
  const groups = []
  const sorted = [...row.slots].sort((a, b) => a.slotIndex - b.slotIndex)
  sorted.forEach((slot) => {
    const last = groups[groups.length - 1]
    if (last && last.endTime === slot.startTime
      && last.sourceType === slot.sourceType
      && last.sourceLabel === slot.sourceLabel) {
      last.endTime = slot.endTime
    } else {
      groups.push({
        startTime: slot.startTime,
        endTime: slot.endTime,
        sourceType: slot.sourceType,
        sourceLabel: slot.sourceLabel
      })
    }
  })
  return groups
}

async function loadBuildings() {
  try {
    const body = await getBuildings()
    buildings.value = body.data || []
  } catch (error) {
    buildings.value = []
  }
}

async function loadRooms() {
  try {
    const params = {}
    if (buildingId.value !== '') params.buildingId = buildingId.value
    const body = await getRooms(params)
    rooms.value = (body.data || []).filter((room) => room.roomType !== 'STUDY')
    if (roomId.value !== '' && !rooms.value.some((room) => String(room.id) === String(roomId.value))) {
      roomId.value = ''
    }
  } catch (error) {
    rooms.value = []
  }
}

async function loadOccupancy() {
  if (!date.value) {
    errorMessage.value = '请选择日期'
    return
  }
  errorMessage.value = ''
  loading.value = true
  try {
    const params = { date: date.value }
    if (buildingId.value !== '') params.buildingId = buildingId.value
    if (roomId.value !== '') params.roomId = roomId.value
    const body = await getRoomOccupancy(params)
    occupancy.value = body.data
  } catch (error) {
    occupancy.value = null
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function handleBuildingChange() {
  roomId.value = ''
  loadRooms()
  loadOccupancy()
}

onMounted(() => {
  loadBuildings()
  loadRooms()
  loadOccupancy()
})
</script>

<style scoped>
.occupancy-page {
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
  background: #fdecec;
  color: #c0392b;
  font-size: 13px;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
  margin-bottom: 14px;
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

.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  margin-bottom: 12px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.legend span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 3px;
  background: #d7dbe0;
}

.dot.course_session {
  background: #5b8def;
}

.dot.room_reservation {
  background: #34a853;
}

.dot.activity {
  background: #f2994a;
}

.summary {
  margin: 0 0 12px;
  color: var(--color-text-weak);
  font-size: 13px;
}

.grid-scroll {
  overflow-x: auto;
  padding-bottom: 6px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.grid {
  min-width: max-content;
  padding: 10px;
}

.grid-row {
  display: grid;
  grid-template-columns: 170px repeat(var(--slot-count, 28), 34px);
  align-items: stretch;
}

.grid-head {
  position: sticky;
  top: 0;
  background: #fff;
  z-index: 1;
}

.room-col {
  position: sticky;
  left: 0;
  z-index: 2;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 2px;
  padding: 6px 10px;
  background: #fff;
  border-right: 1px solid var(--color-border);
}

.grid-head .room-col {
  color: var(--color-text-weak);
  font-size: 12px;
}

.room-cell strong {
  font-size: 13px;
}

.room-cell small {
  color: var(--color-text-weak);
  font-size: 11px;
}

.slot-col {
  height: 30px;
  font-size: 11px;
  color: var(--color-text-weak);
  text-align: center;
  line-height: 30px;
  border-left: 1px solid #f0f2f5;
}

.slot-col.boundary {
  border-left: 1px solid #c9d2de;
}

.slot-cell {
  height: 34px;
  border-left: 1px solid #f0f2f5;
  border-top: 1px solid #f4f6f8;
  font-size: 11px;
  text-align: center;
  line-height: 34px;
  color: #fff;
}

.slot-cell.occupied {
  cursor: help;
}

.slot-cell.course_session {
  background: #5b8def;
}

.slot-cell.room_reservation {
  background: #34a853;
}

.slot-cell.activity {
  background: #f2994a;
}

.details {
  margin-top: 18px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.details h2 {
  margin: 0 0 12px;
  font-size: 15px;
}

.detail-room {
  padding: 10px 0;
  border-top: 1px dashed #e6e9ee;
}

.detail-room:first-of-type {
  border-top: none;
}

.detail-room strong {
  font-size: 13px;
}

.detail-room ul {
  margin: 8px 0 0;
  padding: 0;
  list-style: none;
}

.detail-room li {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 3px 0;
  color: var(--color-text-weak);
  font-size: 12px;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}

.empty {
  padding: 32px 0;
  text-align: center;
}

@media (max-width: 640px) {
  .filters button {
    flex: 1;
  }

  .grid-row {
    grid-template-columns: 120px repeat(var(--slot-count, 28), 32px);
  }

  .room-col {
    padding: 6px;
  }

  .room-cell strong {
    font-size: 12px;
  }
}
</style>
