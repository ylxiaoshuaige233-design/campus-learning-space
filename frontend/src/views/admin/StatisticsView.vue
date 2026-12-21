<template>
  <AdminLayout>
    <section class="statistics">
      <header class="page-head">
        <div>
          <h1>数据统计</h1>
          <p class="subtitle">校园学习空间八类业务运行概览，数据实时聚合自业务表</p>
        </div>
        <router-link class="link" to="/admin">返回管理员端 →</router-link>
      </header>

      <div class="range-bar">
        <div class="presets">
          <button
            v-for="preset in presets"
            :key="preset.days"
            type="button"
            :class="{ active: mode === 'preset' && activeDays === preset.days }"
            @click="applyPreset(preset.days)"
          >
            {{ preset.label }}
          </button>
          <button type="button" :class="{ active: mode === 'custom' }" @click="mode = 'custom'">自定义</button>
        </div>
        <div v-if="mode === 'custom'" class="custom-range">
          <input v-model="customStart" type="date" />
          <span class="sep">至</span>
          <input v-model="customEnd" type="date" />
          <button type="button" class="primary" :disabled="loading" @click="applyCustom">应用</button>
        </div>
        <p class="range-text">
          {{ overview?.range?.startDate || '—' }} 至 {{ overview?.range?.endDate || '—' }}
          <span v-if="overview?.range?.days">· 共 {{ overview.range.days }} 天</span>
        </p>
      </div>

      <p v-if="errorMessage" class="alert error">
        {{ errorMessage }}
        <button type="button" class="retry" @click="loadAll">重试</button>
      </p>

      <p v-if="loading && !overview" class="muted">正在加载统计数据…</p>

      <template v-if="overview">
        <!-- KPI -->
        <section class="kpi-grid">
          <article class="kpi users">
            <span class="kpi-label">平台用户</span>
            <strong class="kpi-value">{{ overview.users.total }}</strong>
            <span class="kpi-sub">学生 {{ overview.users.students }} · 教师 {{ overview.users.teachers }}</span>
            <span class="kpi-foot">启用 {{ overview.users.enabled }} / 停用 {{ overview.users.disabled }}</span>
          </article>
          <article class="kpi seat">
            <span class="kpi-label">座位预约</span>
            <strong class="kpi-value">{{ overview.seat.total }}</strong>
            <span class="kpi-sub">已签到 {{ overview.seat.checkedIn }} · 使用中 {{ overview.seat.inUse }}</span>
            <span class="kpi-foot">爽约 {{ overview.seat.noShow }} · 暂离超时 {{ overview.seat.leaveTimeout }}</span>
          </article>
          <article class="kpi attendance">
            <span class="kpi-label">课堂出勤率</span>
            <strong class="kpi-value">{{ formatRate(overview.attendance.attendanceRate) }}<small>%</small></strong>
            <span class="kpi-sub">考勤记录 {{ overview.attendance.totalRecords }} 条</span>
            <span class="kpi-foot">签到任务 {{ overview.attendance.taskCount }} 个</span>
          </article>
          <article class="kpi repair">
            <span class="kpi-label">报修工单</span>
            <strong class="kpi-value">{{ overview.repair.total }}</strong>
            <span class="kpi-sub">待受理 {{ overview.repair.pending }} · 处理中 {{ overview.repair.processing }}</span>
            <span class="kpi-foot">已完成 {{ overview.repair.done }} · 已关闭 {{ overview.repair.closed }}</span>
          </article>
        </section>

        <!-- 趋势 -->
        <section class="trend-card">
          <header class="section-head">
            <div>
              <h2>近 7 天业务趋势</h2>
              <p class="section-sub">按业务发生日期统计，无数据的日期按 0 展示</p>
            </div>
            <span class="generated">数据生成于 {{ formatDateTime(overview.generatedAt) }}</span>
          </header>

          <div class="legend">
            <span v-for="item in trendSeries" :key="item.key" class="legend-item">
              <i :style="{ background: item.color }"></i>
              {{ item.label }}
              <b>{{ sumOf(item.key) }}</b>
            </span>
          </div>

          <div v-if="trend" class="chart-wrap">
            <svg :viewBox="`0 0 ${chart.width} ${chart.height}`" class="trend-chart" role="img" aria-label="近 7 天业务趋势折线图">
              <g class="grid">
                <template v-for="tick in chart.yTicks" :key="tick">
                  <line :x1="chart.padLeft" :x2="chart.width - chart.padRight" :y1="chart.y(tick)" :y2="chart.y(tick)" />
                  <text :x="chart.padLeft - 8" :y="chart.y(tick) + 4" text-anchor="end">{{ tick }}</text>
                </template>
              </g>
              <g class="x-axis">
                <text
                  v-for="(date, index) in trend.dates"
                  :key="date"
                  :x="chart.x(index)"
                  :y="chart.height - 8"
                  text-anchor="middle"
                >
                  {{ date.slice(5) }}
                </text>
              </g>
              <g v-for="item in trendSeries" :key="item.key" class="series">
                <polyline :points="chart.points(item.key)" :stroke="item.color" fill="none" />
                <circle
                  v-for="(value, index) in trend[item.key]"
                  :key="index"
                  :cx="chart.x(index)"
                  :cy="chart.y(value)"
                  r="3.2"
                  :fill="item.color"
                >
                  <title>{{ trend.dates[index] }} {{ item.label }} {{ value }}</title>
                </circle>
              </g>
            </svg>
          </div>
          <p v-else class="muted">暂时没有趋势数据</p>
        </section>

        <!-- 八类业务 -->
        <section class="business-grid">
          <!-- 用户 -->
          <article class="biz-card">
            <header class="biz-head">
              <span class="biz-icon blue">用</span>
              <div>
                <h3>用户与角色</h3>
                <p>全部账号按角色与状态分布</p>
              </div>
              <strong class="biz-total">{{ overview.users.total }}</strong>
            </header>
            <div class="bar-list">
              <div v-for="row in roleBars" :key="row.label" class="bar-row">
                <span class="bar-label">{{ row.label }}</span>
                <div class="bar-track"><i :class="row.cls" :style="{ width: row.pct + '%' }"></i></div>
                <span class="bar-value">{{ row.value }}</span>
              </div>
            </div>
            <div class="pill-row">
              <span class="pill green">启用 {{ overview.users.enabled }}</span>
              <span class="pill gray">停用 {{ overview.users.disabled }}</span>
            </div>
          </article>

          <!-- 座位 -->
          <article class="biz-card">
            <header class="biz-head">
              <span class="biz-icon blue">座</span>
              <div>
                <h3>座位预约</h3>
                <p>范围内预约状态与履约情况</p>
              </div>
              <strong class="biz-total">{{ overview.seat.total }}</strong>
            </header>
            <div class="bar-list">
              <div v-for="row in seatBars" :key="row.label" class="bar-row">
                <span class="bar-label">{{ row.label }}</span>
                <div class="bar-track"><i :class="row.cls" :style="{ width: row.pct + '%' }"></i></div>
                <span class="bar-value">{{ row.value }}</span>
              </div>
            </div>
            <div class="pill-row">
              <span class="pill green">已签到 {{ overview.seat.checkedIn }}</span>
              <span class="pill red">爽约 {{ overview.seat.noShow }}</span>
              <span class="pill orange">暂离超时 {{ overview.seat.leaveTimeout }}</span>
            </div>
          </article>

          <!-- 课堂签到 -->
          <article class="biz-card">
            <header class="biz-head">
              <span class="biz-icon green">勤</span>
              <div>
                <h3>课堂签到</h3>
                <p>考勤结果分布与出勤率</p>
              </div>
              <strong class="biz-total">{{ formatRate(overview.attendance.attendanceRate) }}%</strong>
            </header>
            <div class="bar-list">
              <div v-for="row in attendanceBars" :key="row.label" class="bar-row">
                <span class="bar-label">{{ row.label }}</span>
                <div class="bar-track"><i :class="row.cls" :style="{ width: row.pct + '%' }"></i></div>
                <span class="bar-value">{{ row.value }}</span>
              </div>
            </div>
            <p class="biz-foot">
              出勤率 =（正常 + 迟到 + 补签）/ 考勤记录，当前共 {{ overview.attendance.totalRecords }} 条
            </p>
          </article>

          <!-- 教室预约 -->
          <article class="biz-card">
            <header class="biz-head">
              <span class="biz-icon teal">室</span>
              <div>
                <h3>教室预约</h3>
                <p>申请状态分布与审核通过率</p>
              </div>
              <strong class="biz-total">{{ overview.room.total }}</strong>
            </header>
            <div class="bar-list">
              <div v-for="row in roomBars" :key="row.label" class="bar-row">
                <span class="bar-label">{{ row.label }}</span>
                <div class="bar-track"><i :class="row.cls" :style="{ width: row.pct + '%' }"></i></div>
                <span class="bar-value">{{ row.value }}</span>
              </div>
            </div>
            <div class="rate-line">
              <span>审核通过率</span>
              <div class="rate-track"><i :style="{ width: overview.room.approvalRate + '%' }"></i></div>
              <strong>{{ formatRate(overview.room.approvalRate) }}%</strong>
            </div>
          </article>

          <!-- 学习活动 -->
          <article class="biz-card">
            <header class="biz-head">
              <span class="biz-icon purple">活</span>
              <div>
                <h3>学习活动</h3>
                <p>活动状态与报名签到转化</p>
              </div>
              <strong class="biz-total">{{ overview.activity.total }}</strong>
            </header>
            <div class="status-tiles">
              <div class="tile">
                <span>进行中</span>
                <strong>{{ overview.activity.published }}</strong>
              </div>
              <div class="tile">
                <span>已结束</span>
                <strong>{{ overview.activity.finished }}</strong>
              </div>
              <div class="tile">
                <span>已取消</span>
                <strong>{{ overview.activity.cancelled }}</strong>
              </div>
            </div>
            <div class="rate-line">
              <span>签到 / 报名</span>
              <div class="rate-track"><i :style="{ width: overview.activity.participationRate + '%' }"></i></div>
              <strong>{{ formatRate(overview.activity.participationRate) }}%</strong>
            </div>
            <div class="pill-row">
              <span class="pill blue">报名通过 {{ overview.activity.approvedEnrollments }}</span>
              <span class="pill green">签到 {{ overview.activity.signCount }}</span>
              <span class="pill gray">反馈 {{ overview.activity.feedbackCount }}</span>
            </div>
          </article>

          <!-- 设备 -->
          <article class="biz-card">
            <header class="biz-head">
              <span class="biz-icon amber">台</span>
              <div>
                <h3>设备借还</h3>
                <p>库存快照与范围内借还动作</p>
              </div>
              <strong class="biz-total">{{ overview.equipment.totalQty }}</strong>
            </header>
            <div class="stock-bar" :title="`总库存 ${overview.equipment.totalQty}`">
              <i class="stock available" :style="{ width: stockPct('availableQty') + '%' }"></i>
              <i class="stock locked" :style="{ width: stockPct('lockedQty') + '%' }"></i>
              <i class="stock borrowed" :style="{ width: stockPct('borrowedQty') + '%' }"></i>
              <i class="stock repairing" :style="{ width: stockPct('repairingQty') + '%' }"></i>
            </div>
            <div class="legend small">
              <span class="legend-item"><i class="dot available"></i>可借 {{ overview.equipment.availableQty }}</span>
              <span class="legend-item"><i class="dot locked"></i>锁定 {{ overview.equipment.lockedQty }}</span>
              <span class="legend-item"><i class="dot borrowed"></i>借出 {{ overview.equipment.borrowedQty }}</span>
              <span class="legend-item"><i class="dot repairing"></i>维修 {{ overview.equipment.repairingQty }}</span>
            </div>
            <div class="mini-stats">
              <div><span>审核通过</span><strong>{{ overview.equipment.reviewedInRange }}</strong></div>
              <div><span>已领取</span><strong>{{ overview.equipment.pickedUpInRange }}</strong></div>
              <div><span>已归还</span><strong>{{ overview.equipment.returnedInRange }}</strong></div>
              <div class="danger"><span>当前逾期</span><strong>{{ overview.equipment.overdue }}</strong></div>
            </div>
            <div class="pill-row">
              <span class="pill orange">待审核 {{ overview.equipment.pending }}</span>
              <span class="pill blue">待领取 {{ overview.equipment.approved }}</span>
              <span class="pill blue">借用中 {{ overview.equipment.borrowed }}</span>
              <span class="pill green">已归还 {{ overview.equipment.returned }}</span>
            </div>
          </article>

          <!-- 信用 -->
          <article class="biz-card">
            <header class="biz-head">
              <span class="biz-icon red">信</span>
              <div>
                <h3>信用管理</h3>
                <p>范围内信用事件、处置与申诉</p>
              </div>
              <strong class="biz-total">{{ overview.credit.eventCount }}</strong>
            </header>
            <div class="bar-list">
              <div v-for="row in creditBars" :key="row.label" class="bar-row">
                <span class="bar-label">{{ row.label }}</span>
                <div class="bar-track"><i :class="row.cls" :style="{ width: row.pct + '%' }"></i></div>
                <span class="bar-value">{{ row.value }}</span>
              </div>
            </div>
            <div class="pill-row">
              <span class="pill blue">有效处置 {{ overview.credit.validActions }}</span>
              <span class="pill gray">已撤销 {{ overview.credit.revokedActions }}</span>
            </div>
            <div class="pill-row">
              <span class="pill orange">申诉待处理 {{ overview.credit.appealPending }}</span>
              <span class="pill green">申诉通过 {{ overview.credit.appealApproved }}</span>
              <span class="pill gray">申诉驳回 {{ overview.credit.appealRejected }}</span>
            </div>
          </article>

          <!-- 报修 -->
          <article class="biz-card">
            <header class="biz-head">
              <span class="biz-icon amber">修</span>
              <div>
                <h3>报修工单</h3>
                <p>工单状态与报修对象分布</p>
              </div>
              <strong class="biz-total">{{ overview.repair.total }}</strong>
            </header>
            <div class="bar-list">
              <div v-for="row in repairBars" :key="row.label" class="bar-row">
                <span class="bar-label">{{ row.label }}</span>
                <div class="bar-track"><i :class="row.cls" :style="{ width: row.pct + '%' }"></i></div>
                <span class="bar-value">{{ row.value }}</span>
              </div>
            </div>
            <div class="pill-row">
              <span class="pill blue">房间 {{ overview.repair.roomCount }}</span>
              <span class="pill green">座位 {{ overview.repair.seatCount }}</span>
              <span class="pill purple">设备 {{ overview.repair.equipmentCount }}</span>
            </div>
          </article>
        </section>

        <p class="footnote">
          统计口径：预约、活动、报修按业务创建日期归属范围；设备借还按审核、领取、归还动作日期归属范围，库存为当前快照；信用按事件与处置时间归属范围。
        </p>
      </template>
    </section>
  </AdminLayout>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import AdminLayout from '../../layouts/AdminLayout.vue'
import { getStatisticsOverview, getStatisticsTrends } from '../../api/statistics'

const presets = [
  { days: 7, label: '近 7 天' },
  { days: 30, label: '近 30 天' },
  { days: 90, label: '近 90 天' }
]

const presetsState = reactive({ mode: 'preset', activeDays: 30 })
const mode = computed({
  get: () => presetsState.mode,
  set: (value) => { presetsState.mode = value }
})
const activeDays = computed(() => presetsState.activeDays)

const overview = ref(null)
const trend = ref(null)
const loading = ref(false)
const errorMessage = ref('')

const customStart = ref('')
const customEnd = ref('')

function pad(value) {
  return String(value).padStart(2, '0')
}

function toDateInput(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function dateRange(days) {
  const end = new Date()
  const start = new Date()
  start.setDate(end.getDate() - (days - 1))
  return { startDate: toDateInput(start), endDate: toDateInput(end) }
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function formatRate(value) {
  const num = Number(value || 0)
  return Number.isInteger(num) ? String(num) : num.toFixed(1)
}

async function loadOverview(startDate, endDate) {
  loading.value = true
  errorMessage.value = ''
  try {
    const body = await getStatisticsOverview({ startDate, endDate })
    overview.value = body.data
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function loadTrends() {
  try {
    const body = await getStatisticsTrends()
    trend.value = body.data
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function loadAll() {
  await Promise.all([loadOverview(customStart.value, customEnd.value), loadTrends()])
}

function applyPreset(days) {
  presetsState.mode = 'preset'
  presetsState.activeDays = days
  const { startDate, endDate } = dateRange(days)
  customStart.value = startDate
  customEnd.value = endDate
  loadOverview(startDate, endDate)
}

function applyCustom() {
  if (!customStart.value || !customEnd.value) {
    errorMessage.value = '请选择完整的开始与结束日期'
    return
  }
  if (customStart.value > customEnd.value) {
    errorMessage.value = '开始日期不能晚于结束日期'
    return
  }
  presetsState.mode = 'custom'
  loadOverview(customStart.value, customEnd.value)
}

// ---------- 条形数据 ----------
function toBars(list) {
  const max = Math.max(1, ...list.map((item) => item.value || 0))
  return list.map((item) => ({ ...item, value: item.value || 0, pct: Math.round(((item.value || 0) / max) * 100) }))
}

const roleBars = computed(() => toBars([
  { label: '学生', value: overview.value.users.students, cls: 'blue' },
  { label: '教师', value: overview.value.users.teachers, cls: 'green' },
  { label: '管理员', value: overview.value.users.admins, cls: 'purple' }
]))

const seatBars = computed(() => toBars([
  { label: '待签到', value: overview.value.seat.waitCheckin, cls: 'orange' },
  { label: '使用中', value: overview.value.seat.inUse, cls: 'blue' },
  { label: '暂离', value: overview.value.seat.tempLeave, cls: 'purple' },
  { label: '已完成', value: overview.value.seat.finished, cls: 'green' },
  { label: '已取消', value: overview.value.seat.cancelled, cls: 'gray' },
  { label: '已释放', value: overview.value.seat.released, cls: 'red' }
]))

const attendanceBars = computed(() => toBars([
  { label: '正常', value: overview.value.attendance.normal, cls: 'green' },
  { label: '迟到', value: overview.value.attendance.late, cls: 'orange' },
  { label: '缺勤', value: overview.value.attendance.absent, cls: 'red' },
  { label: '请假', value: overview.value.attendance.leave, cls: 'blue' },
  { label: '补签', value: overview.value.attendance.makeup, cls: 'purple' }
]))

const roomBars = computed(() => toBars([
  { label: '待审核', value: overview.value.room.pending, cls: 'orange' },
  { label: '已通过', value: overview.value.room.approved, cls: 'green' },
  { label: '已驳回', value: overview.value.room.rejected, cls: 'red' },
  { label: '已取消', value: overview.value.room.cancelled, cls: 'gray' },
  { label: '已完成', value: overview.value.room.finished, cls: 'blue' }
]))

const creditBars = computed(() => toBars([
  { label: '座位爽约', value: overview.value.credit.noShow, cls: 'red' },
  { label: '暂离超时', value: overview.value.credit.leaveTimeout, cls: 'orange' },
  { label: '设备逾期', value: overview.value.credit.equipmentOverdue, cls: 'purple' }
]))

const repairBars = computed(() => toBars([
  { label: '待受理', value: overview.value.repair.pending, cls: 'orange' },
  { label: '处理中', value: overview.value.repair.processing, cls: 'blue' },
  { label: '已完成', value: overview.value.repair.done, cls: 'green' },
  { label: '已关闭', value: overview.value.repair.closed, cls: 'gray' }
]))

function stockPct(key) {
  const total = overview.value?.equipment?.totalQty || 0
  const value = overview.value?.equipment?.[key] || 0
  if (!total) return 0
  return Math.round((value / total) * 1000) / 10
}

// ---------- 趋势图 ----------
const trendSeries = [
  { key: 'seatReservations', label: '座位预约', color: '#2f6fed' },
  { key: 'roomReservations', label: '教室预约', color: '#2f9e5f' },
  { key: 'equipmentPickups', label: '设备领取', color: '#6b46c1' },
  { key: 'repairs', label: '报修工单', color: '#d97706' }
]

function sumOf(key) {
  return (trend.value?.[key] || []).reduce((total, value) => total + value, 0)
}

function niceStep(raw) {
  if (raw <= 1) return 1
  const power = Math.pow(10, Math.floor(Math.log10(raw)))
  const norm = raw / power
  const factor = norm <= 1 ? 1 : norm <= 2 ? 2 : norm <= 5 ? 5 : 10
  return factor * power
}

const chart = computed(() => {
  const width = 760
  const height = 260
  const padLeft = 40
  const padRight = 16
  const padTop = 16
  const padBottom = 30
  const data = trend.value || { dates: [] }
  const count = Math.max(1, (data.dates || []).length)
  const values = trendSeries.flatMap((item) => data[item.key] || [])
  const maxValue = Math.max(1, ...values)
  const step = niceStep(maxValue / 4)
  const top = step * 4
  const innerWidth = width - padLeft - padRight
  const innerHeight = height - padTop - padBottom
  const x = (index) => padLeft + (count <= 1 ? innerWidth / 2 : (innerWidth * index) / (count - 1))
  const y = (value) => padTop + innerHeight * (1 - value / top)

  return {
    width,
    height,
    padLeft,
    padRight,
    yTicks: [0, step, step * 2, step * 3, top],
    x,
    y,
    points(key) {
      return (data[key] || []).map((value, index) => `${x(index)},${y(value)}`).join(' ')
    }
  }
})

onMounted(() => {
  const { startDate, endDate } = dateRange(30)
  customStart.value = startDate
  customEnd.value = endDate
  loadAll()
})
</script>

<style scoped>
.statistics {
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
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  background: #fdecec;
  color: #c0392b;
}

.retry {
  height: 28px;
  padding: 0 12px;
  border: 1px solid #e8b4b4;
  border-radius: 6px;
  background: #fff;
  color: #c0392b;
  font-size: 12px;
}

.range-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.presets {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.presets button {
  height: 32px;
  padding: 0 14px;
  border: 1px solid var(--color-border);
  border-radius: 16px;
  background: #fff;
  color: var(--color-text);
  font-size: 13px;
}

.presets button.active {
  border-color: var(--color-primary);
  background: #e8f0fe;
  color: var(--color-primary);
  font-weight: 600;
}

.custom-range {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.custom-range input {
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  font-size: 13px;
}

.custom-range .sep {
  color: var(--color-text-weak);
  font-size: 12px;
}

.primary {
  height: 34px;
  padding: 0 16px;
  border: 1px solid var(--color-primary);
  border-radius: 8px;
  background: var(--color-primary);
  color: #fff;
  font-size: 13px;
}

.range-text {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}

/* KPI */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
  margin-bottom: 18px;
}

.kpi {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 16px 18px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fff;
  overflow: hidden;
}

.kpi::before {
  content: '';
  position: absolute;
  inset: 0 auto 0 0;
  width: 4px;
}

.kpi.users::before { background: #2f6fed; }
.kpi.seat::before { background: #6b46c1; }
.kpi.attendance::before { background: #2f9e5f; }
.kpi.repair::before { background: #d97706; }

.kpi-label {
  color: var(--color-text-weak);
  font-size: 12px;
}

.kpi-value {
  font-size: 30px;
  line-height: 1.1;
  letter-spacing: -0.5px;
}

.kpi-value small {
  margin-left: 2px;
  font-size: 15px;
  font-weight: 500;
  color: var(--color-text-weak);
}

.kpi-sub {
  color: var(--color-text);
  font-size: 12px;
}

.kpi-foot {
  color: var(--color-text-weak);
  font-size: 12px;
}

/* 趋势 */
.trend-card {
  margin-bottom: 18px;
  padding: 18px 20px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fff;
}

.section-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 12px;
}

.section-head h2 {
  margin: 0 0 4px;
  font-size: 16px;
}

.section-sub {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
}

.generated {
  color: var(--color-text-weak);
  font-size: 12px;
  white-space: nowrap;
}

.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin-bottom: 8px;
}

.legend.small {
  gap: 12px;
  margin: 10px 0 0;
}

.legend-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.legend-item i {
  width: 10px;
  height: 10px;
  border-radius: 3px;
}

.legend-item b {
  color: var(--color-text);
  font-weight: 600;
}

.legend-item .dot {
  border-radius: 50%;
}

.dot.available { background: #2f9e5f; }
.dot.locked { background: #d97706; }
.dot.borrowed { background: #2f6fed; }
.dot.repairing { background: #c0392b; }

.chart-wrap {
  overflow-x: auto;
}

.trend-chart {
  display: block;
  width: 100%;
  min-width: 560px;
  height: auto;
}

.grid line {
  stroke: #eef1f5;
  stroke-width: 1;
}

.grid text {
  fill: #9aa3af;
  font-size: 11px;
}

.x-axis text {
  fill: #9aa3af;
  font-size: 11px;
}

.series polyline {
  stroke-width: 2;
  stroke-linejoin: round;
  stroke-linecap: round;
}

/* 八类业务 */
.business-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 14px;
}

.biz-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px 18px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fff;
}

.biz-head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.biz-icon {
  width: 36px;
  height: 36px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 9px;
  font-weight: 600;
  font-size: 15px;
}

.biz-icon.blue { background: #e8f0fe; color: #1f4fbf; }
.biz-icon.green { background: #e9f7ef; color: #1e7e45; }
.biz-icon.teal { background: #e6f6f5; color: #0f766e; }
.biz-icon.purple { background: #f3eefc; color: #6b46c1; }
.biz-icon.amber { background: #fff6e5; color: #b7791f; }
.biz-icon.red { background: #fdeeee; color: #c0392b; }

.biz-head h3 {
  margin: 0 0 2px;
  font-size: 15px;
}

.biz-head p {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
}

.biz-total {
  margin-left: auto;
  font-size: 24px;
  letter-spacing: -0.5px;
}

.bar-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.bar-row {
  display: grid;
  grid-template-columns: 56px 1fr 44px;
  align-items: center;
  gap: 10px;
}

.bar-label {
  color: var(--color-text-weak);
  font-size: 12px;
}

.bar-track {
  height: 8px;
  border-radius: 4px;
  background: #f2f4f7;
  overflow: hidden;
}

.bar-track i {
  display: block;
  height: 100%;
  min-width: 2px;
  border-radius: 4px;
  transition: width 0.3s ease;
}

.bar-value {
  text-align: right;
  font-size: 12px;
  color: var(--color-text);
  font-variant-numeric: tabular-nums;
}

.bar-track i.blue { background: #2f6fed; }
.bar-track i.green { background: #2f9e5f; }
.bar-track i.orange { background: #d97706; }
.bar-track i.red { background: #d64545; }
.bar-track i.purple { background: #6b46c1; }
.bar-track i.gray { background: #a0aec0; }

.pill-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.pill {
  padding: 3px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #f2f4f7;
  color: #5c6470;
}

.pill.blue { background: #e8f0fe; color: #1f4fbf; }
.pill.green { background: #e9f7ef; color: #1e7e45; }
.pill.orange { background: #fff6e5; color: #b7791f; }
.pill.red { background: #fdeeee; color: #c0392b; }
.pill.purple { background: #f3eefc; color: #6b46c1; }
.pill.gray { background: #f2f3f5; color: #5c6470; }

.biz-foot {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
  line-height: 1.6;
}

.rate-line {
  display: grid;
  grid-template-columns: 76px 1fr 52px;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: var(--color-text-weak);
}

.rate-track {
  height: 8px;
  border-radius: 4px;
  background: #f2f4f7;
  overflow: hidden;
}

.rate-track i {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #2f6fed, #5b8ff9);
}

.rate-line strong {
  text-align: right;
  color: var(--color-text);
  font-size: 13px;
}

.status-tiles {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}

.tile {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 12px;
  border-radius: 9px;
  background: #f8fafc;
}

.tile span {
  color: var(--color-text-weak);
  font-size: 12px;
}

.tile strong {
  font-size: 20px;
}

.stock-bar {
  display: flex;
  height: 10px;
  border-radius: 5px;
  overflow: hidden;
  background: #f2f4f7;
}

.stock {
  display: block;
  height: 100%;
}

.stock.available { background: #2f9e5f; }
.stock.locked { background: #d97706; }
.stock.borrowed { background: #2f6fed; }
.stock.repairing { background: #c0392b; }

.mini-stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
}

.mini-stats div {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f8fafc;
}

.mini-stats span {
  color: var(--color-text-weak);
  font-size: 11px;
}

.mini-stats strong {
  font-size: 16px;
}

.mini-stats .danger strong {
  color: #c0392b;
}

.footnote {
  margin: 16px 0 0;
  color: var(--color-text-weak);
  font-size: 12px;
  line-height: 1.7;
}

@media (max-width: 1024px) {
  .kpi-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .business-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .range-bar {
    flex-direction: column;
    align-items: stretch;
  }

  .presets button {
    flex: 1;
  }

  .custom-range {
    display: grid;
    grid-template-columns: 1fr auto 1fr;
  }

  .custom-range input {
    width: 100%;
  }

  .custom-range .primary {
    grid-column: 1 / -1;
  }

  .range-text {
    text-align: center;
  }

  .kpi-grid {
    grid-template-columns: 1fr;
  }

  .kpi-value {
    font-size: 26px;
  }

  .section-head {
    flex-direction: column;
    gap: 4px;
  }

  .biz-card {
    padding: 14px;
  }

  .biz-head {
    flex-wrap: wrap;
  }

  .biz-total {
    font-size: 20px;
  }

  .mini-stats {
    grid-template-columns: repeat(2, 1fr);
  }

  .bar-row {
    grid-template-columns: 50px 1fr 38px;
    gap: 8px;
  }
}
</style>
