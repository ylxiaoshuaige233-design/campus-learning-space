<template>
  <TeacherLayout>
    <section class="attendance-page">
      <header class="page-head">
        <div>
          <h1>课堂扫码签到</h1>
          <p class="subtitle">创建课次、发起签到、展示动态二维码并查看签到统计</p>
        </div>
        <div class="filters">
          <label class="filter">
            <span>课程</span>
            <select v-model.number="courseId" @change="onCourseChange">
              <option v-for="course in courses" :key="course.id" :value="course.id">
                {{ course.courseName }}（{{ course.semester }}）
              </option>
            </select>
          </label>
          <label class="filter">
            <span>教学班</span>
            <select v-model.number="classId" @change="onClassChange">
              <option v-for="item in currentClasses" :key="item.id" :value="item.id">
                {{ item.className }}（{{ item.studentCount }} 人）
              </option>
            </select>
          </label>
          <button type="button" class="primary" :disabled="!classId" @click="openCreateSession">
            新建课次
          </button>
        </div>
      </header>

      <p v-if="notice" class="notice">{{ notice }}</p>
      <p v-if="errorMessage" class="error-banner">{{ errorMessage }}</p>

      <div class="layout">
        <aside class="panel">
          <div class="panel-head">
            <h2>课次列表</h2>
            <button type="button" class="ghost" :disabled="loading.sessions" @click="loadSessions">
              刷新
            </button>
          </div>

          <div v-if="loading.sessions" class="placeholder">加载中…</div>
          <div v-else-if="!sessions.length" class="placeholder">
            暂无课次，请先点击「新建课次」
          </div>
          <ul v-else class="session-list">
            <li
              v-for="session in sessions"
              :key="session.id"
              :class="['session-item', { active: selectedTaskId && session.taskId === selectedTaskId }]"
            >
              <div class="session-main">
                <strong>{{ formatDate(session.sessionDate) }}</strong>
                <span>{{ formatTime(session.startTime) }} - {{ formatTime(session.endTime) }}</span>
                <span class="muted">{{ session.buildingName }} {{ session.roomName }}</span>
              </div>
              <div class="session-side">
                <span v-if="session.taskId" :class="['badge', session.taskStatus === 'OPEN' ? 'open' : 'closed']">
                  {{ session.taskStatusText }}
                </span>
                <button
                  v-if="session.taskId"
                  type="button"
                  class="ghost"
                  @click="selectSession(session)"
                >
                  查看签到
                </button>
                <button
                  v-else
                  type="button"
                  class="primary small"
                  :disabled="actionLoading"
                  @click="createTask(session)"
                >
                  发起签到
                </button>
              </div>
            </li>
          </ul>

          <div class="roster">
            <div class="panel-head">
              <h3>学生名单</h3>
              <span class="muted">{{ students.length }} 人</span>
            </div>
            <div v-if="!students.length" class="placeholder">当前教学班暂无学生</div>
            <ul v-else class="roster-list">
              <li v-for="student in students" :key="student.studentId">
                <span>{{ student.realName }}</span>
                <span class="muted">{{ student.userNo }}</span>
              </li>
            </ul>
          </div>
        </aside>

        <main class="panel detail-panel">
          <div v-if="!selectedTaskId" class="placeholder large">
            请选择课次发起签到，或点击「查看签到」查看任务详情
          </div>
          <div v-else-if="loading.detail && !detail" class="placeholder large">加载签到任务…</div>

          <template v-else-if="detail">
            <div class="detail-head">
              <div>
                <h2>{{ detail.task.courseName }} · {{ detail.task.className }}</h2>
                <p class="muted">
                  {{ formatDate(detail.task.sessionDate) }}
                  {{ formatTime(detail.task.sessionStart) }} - {{ formatTime(detail.task.sessionEnd) }}
                  · {{ detail.task.buildingName }} {{ detail.task.roomName }}
                </p>
                <p class="muted">
                  签到开放 {{ formatDateTime(detail.task.openTime) }}
                  至 {{ formatDateTime(detail.task.closeTime) }}
                </p>
              </div>
              <div class="detail-actions">
                <span :class="['badge', detail.task.status === 'OPEN' ? 'open' : 'closed']">
                  {{ detail.task.statusText }}
                </span>
                <button
                  v-if="detail.task.status === 'OPEN'"
                  type="button"
                  class="danger"
                  :disabled="actionLoading"
                  @click="handleCloseTask"
                >
                  结束签到
                </button>
              </div>
            </div>

            <div class="qr-row">
              <div class="qr-card">
                <AttendanceQrCode v-if="qrContent" :value="qrContent" :size="220" />
                <div v-else class="qr-ended">
                  {{ detail.task.status === 'OPEN' ? '二维码加载中…' : '签到已结束' }}
                </div>
                <p v-if="detail.task.status === 'OPEN'" class="qr-tip">
                  二维码 <strong>{{ qrSeconds }}</strong> 秒后刷新
                </p>
                <p v-else class="qr-tip">学生已无法继续扫码签到</p>
                <p class="qr-hint">学生使用手机扫码，登录后即可签到</p>
              </div>

              <div class="stats">
                <div class="stat total">
                  <span>应到</span>
                  <strong>{{ detail.stats.total }}</strong>
                </div>
                <div class="stat normal">
                  <span>正常</span>
                  <strong>{{ detail.stats.normal }}</strong>
                </div>
                <div class="stat late">
                  <span>迟到</span>
                  <strong>{{ detail.stats.late }}</strong>
                </div>
                <div class="stat absent">
                  <span>缺勤</span>
                  <strong>{{ detail.stats.absent }}</strong>
                </div>
                <div class="stat leave">
                  <span>请假</span>
                  <strong>{{ detail.stats.leave }}</strong>
                </div>
                <div class="stat makeup">
                  <span>补签</span>
                  <strong>{{ detail.stats.makeup }}</strong>
                </div>
                <div class="stat unsigned">
                  <span>未签到</span>
                  <strong>{{ detail.stats.unsigned }}</strong>
                </div>
              </div>
            </div>

            <section class="block">
              <div class="panel-head">
                <h3>学生签到明细</h3>
                <span class="muted">每 5 秒自动刷新</span>
              </div>
              <div class="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>学号</th>
                      <th>姓名</th>
                      <th>出勤状态</th>
                      <th>签到时间</th>
                      <th>请假申请</th>
                      <th>补签申请</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="row in detail.students" :key="row.studentId">
                      <td>{{ row.userNo }}</td>
                      <td>{{ row.realName }}</td>
                      <td>
                        <span :class="['result', (row.resultStatus || 'unsigned').toLowerCase()]">
                          {{ row.resultText || '未签到' }}
                        </span>
                      </td>
                      <td>{{ formatDateTime(row.signTime) }}</td>
                      <td>{{ row.leaveStatusText || '—' }}</td>
                      <td>{{ row.makeupStatusText || '—' }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </section>

            <div class="applications">
              <section class="block">
                <div class="panel-head">
                  <h3>请假申请</h3>
                  <span class="muted">待审核 {{ detail.stats.pendingLeave }}</span>
                </div>
                <div v-if="!detail.leaves.length" class="placeholder">暂无请假申请</div>
                <ul v-else class="apply-list">
                  <li v-for="row in detail.leaves" :key="row.id">
                    <div class="apply-main">
                      <strong>{{ row.studentName }}</strong>
                      <span class="muted">{{ row.userNo }}</span>
                      <p>{{ row.reason }}</p>
                      <span class="muted">{{ formatDateTime(row.createdAt) }}</span>
                    </div>
                    <div class="apply-side">
                      <span :class="['apply-status', row.status.toLowerCase()]">{{ row.statusText }}</span>
                      <template v-if="row.status === 'PENDING'">
                        <button type="button" class="primary small" :disabled="reviewingId === row.id" @click="review('leave', row, true)">
                          通过
                        </button>
                        <button type="button" class="ghost small" :disabled="reviewingId === row.id" @click="review('leave', row, false)">
                          驳回
                        </button>
                      </template>
                    </div>
                  </li>
                </ul>
              </section>

              <section class="block">
                <div class="panel-head">
                  <h3>补签申请</h3>
                  <span class="muted">待审核 {{ detail.stats.pendingMakeup }}</span>
                </div>
                <div v-if="!detail.makeups.length" class="placeholder">暂无补签申请</div>
                <ul v-else class="apply-list">
                  <li v-for="row in detail.makeups" :key="row.id">
                    <div class="apply-main">
                      <strong>{{ row.studentName }}</strong>
                      <span class="muted">{{ row.userNo }}</span>
                      <p>{{ row.reason }}</p>
                      <span class="muted">{{ formatDateTime(row.createdAt) }}</span>
                    </div>
                    <div class="apply-side">
                      <span :class="['apply-status', row.status.toLowerCase()]">{{ row.statusText }}</span>
                      <template v-if="row.status === 'PENDING'">
                        <button type="button" class="primary small" :disabled="reviewingId === row.id" @click="review('makeup', row, true)">
                          通过
                        </button>
                        <button type="button" class="ghost small" :disabled="reviewingId === row.id" @click="review('makeup', row, false)">
                          驳回
                        </button>
                      </template>
                    </div>
                  </li>
                </ul>
              </section>
            </div>
          </template>
        </main>
      </div>

      <div v-if="createOpen" class="modal-mask" @click.self="createOpen = false">
        <div class="modal">
          <h2>新建课次</h2>
          <p class="muted">课次时间需按 30 分钟对齐，保存后自动占用教室时段</p>

          <label class="field">
            <span>上课日期</span>
            <input v-model="sessionForm.sessionDate" type="date" />
          </label>
          <div class="field-row">
            <label class="field">
              <span>开始时间</span>
              <input v-model="sessionForm.startTime" type="time" step="1800" />
            </label>
            <label class="field">
              <span>结束时间</span>
              <input v-model="sessionForm.endTime" type="time" step="1800" />
            </label>
          </div>
          <label class="field">
            <span>教室</span>
            <select v-model.number="sessionForm.roomId">
              <option v-for="room in classrooms" :key="room.id" :value="room.id">
                {{ room.buildingName }} {{ room.roomName }}（{{ room.capacity }} 人）
              </option>
            </select>
          </label>

          <p v-if="createError" class="error-banner">{{ createError }}</p>

          <div class="modal-actions">
            <button type="button" class="ghost" @click="createOpen = false">取消</button>
            <button type="button" class="primary" :disabled="creatingSession" @click="submitSession">
              {{ creatingSession ? '保存中…' : '保存课次' }}
            </button>
          </div>
        </div>
      </div>
    </section>
  </TeacherLayout>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import TeacherLayout from '../../layouts/TeacherLayout.vue'
import AttendanceQrCode from '../../components/attendance/AttendanceQrCode.vue'
import {
  getClassrooms,
  getClassSessions,
  getClassStudents,
  getTeacherCourses,
  createSession
} from '../../api/teaching'
import {
  closeTask,
  createTask as createAttendanceTask,
  getTaskDetail,
  getTaskToken,
  reviewLeave,
  reviewMakeup
} from '../../api/attendance'

const courses = ref([])
const courseId = ref(null)
const classId = ref(null)
const students = ref([])
const sessions = ref([])
const classrooms = ref([])

const selectedTaskId = ref(null)
const detail = ref(null)
const qr = ref(null)
const qrSeconds = ref(0)

const loading = reactive({ courses: false, sessions: false, detail: false })
const actionLoading = ref(false)
const reviewingId = ref(null)

const notice = ref('')
const errorMessage = ref('')
let noticeTimer = null

const createOpen = ref(false)
const creatingSession = ref(false)
const createError = ref('')
const sessionForm = reactive({
  roomId: null,
  sessionDate: todayString(),
  startTime: '08:00',
  endTime: '09:40'
})

let pollTimer = null
let qrRefreshTimer = null
let qrCountdownTimer = null

const currentClasses = computed(() => {
  const course = courses.value.find((item) => item.id === courseId.value)
  return course ? course.classes : []
})

const currentClass = computed(() => currentClasses.value.find((item) => item.id === classId.value) || null)

const qrContent = computed(() => {
  if (!qr.value || !selectedTaskId.value || !detail.value || detail.value.task.status !== 'OPEN') {
    return ''
  }
  const origin = window.location.origin
  return `${origin}/h5/class-sign/${selectedTaskId.value}?token=${qr.value.token}`
})

onMounted(async () => {
  await Promise.all([loadCourses(), loadClassrooms()])
})

onBeforeUnmount(() => {
  stopPolling()
  stopQrTimers()
  if (noticeTimer) {
    clearTimeout(noticeTimer)
  }
})

async function loadCourses() {
  loading.courses = true
  try {
    const body = await getTeacherCourses()
    courses.value = body.data || []
    if (courses.value.length) {
      courseId.value = courses.value[0].id
      const firstClass = courses.value[0].classes[0]
      classId.value = firstClass ? firstClass.id : null
      if (classId.value) {
        await loadClassData()
      }
    }
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.courses = false
  }
}

async function loadClassrooms() {
  try {
    const body = await getClassrooms()
    classrooms.value = body.data || []
    if (classrooms.value.length) {
      sessionForm.roomId = classrooms.value[0].id
    }
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function onCourseChange() {
  const firstClass = currentClasses.value[0]
  classId.value = firstClass ? firstClass.id : null
  resetTask()
  students.value = []
  sessions.value = []
  if (classId.value) {
    await loadClassData()
  }
}

async function onClassChange() {
  resetTask()
  await loadClassData()
}

async function loadClassData() {
  if (!classId.value) {
    return
  }
  await Promise.all([loadStudents(), loadSessions()])
}

async function loadStudents() {
  if (!classId.value) {
    return
  }
  try {
    const body = await getClassStudents(classId.value)
    students.value = body.data || []
  } catch (error) {
    errorMessage.value = error.message
  }
}

async function loadSessions() {
  if (!classId.value) {
    return
  }
  loading.sessions = true
  try {
    const body = await getClassSessions(classId.value)
    sessions.value = body.data || []
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.sessions = false
  }
}

function resetTask() {
  stopPolling()
  stopQrTimers()
  selectedTaskId.value = null
  detail.value = null
  qr.value = null
  qrSeconds.value = 0
}

async function createTask(session) {
  if (!window.confirm(`确定为 ${formatDate(session.sessionDate)} ${formatTime(session.startTime)} 的课次发起签到？`)) {
    return
  }
  actionLoading.value = true
  try {
    const body = await createAttendanceTask(session.id)
    showNotice('签到任务已创建')
    await loadSessions()
    selectedTaskId.value = body.data.taskId
    detail.value = null
    await loadDetail()
    if (detail.value && detail.value.task.status === 'OPEN') {
      await loadQr()
      startPolling()
    }
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    actionLoading.value = false
  }
}

async function selectSession(session) {
  if (!session.taskId) {
    return
  }
  stopPolling()
  stopQrTimers()
  selectedTaskId.value = session.taskId
  detail.value = null
  qr.value = null
  qrSeconds.value = 0
  await loadDetail()
  if (detail.value && detail.value.task.status === 'OPEN') {
    await loadQr()
    startPolling()
  }
}

async function loadDetail(silent = false) {
  if (!selectedTaskId.value) {
    return
  }
  if (!silent) {
    loading.detail = true
  }
  try {
    const body = await getTaskDetail(selectedTaskId.value)
    detail.value = body.data
    if (detail.value.task.status !== 'OPEN') {
      stopPolling()
      stopQrTimers()
      qr.value = null
      qrSeconds.value = 0
    }
  } catch (error) {
    if (!silent) {
      errorMessage.value = error.message
    }
  } finally {
    if (!silent) {
      loading.detail = false
    }
  }
}

async function loadQr() {
  if (!selectedTaskId.value) {
    return
  }
  try {
    const body = await getTaskToken(selectedTaskId.value)
    qr.value = body.data
    const serverMs = new Date(body.data.serverTime).getTime()
    const expireMs = new Date(body.data.expireAt).getTime()
    const remain = Math.max(1, Math.round((expireMs - serverMs) / 1000))
    qrSeconds.value = remain

    if (qrCountdownTimer) {
      clearInterval(qrCountdownTimer)
    }
    qrCountdownTimer = setInterval(() => {
      if (qrSeconds.value > 0) {
        qrSeconds.value -= 1
      }
    }, 1000)

    if (qrRefreshTimer) {
      clearTimeout(qrRefreshTimer)
    }
    qrRefreshTimer = setTimeout(() => {
      loadQr()
    }, (remain + 1) * 1000)
  } catch (error) {
    qr.value = null
    qrSeconds.value = 0
    if (detail.value && detail.value.task.status === 'OPEN') {
      errorMessage.value = error.message
    }
  }
}

function startPolling() {
  stopPolling()
  pollTimer = setInterval(() => loadDetail(true), 5000)
}

function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

function stopQrTimers() {
  if (qrRefreshTimer) {
    clearTimeout(qrRefreshTimer)
    qrRefreshTimer = null
  }
  if (qrCountdownTimer) {
    clearInterval(qrCountdownTimer)
    qrCountdownTimer = null
  }
}

async function handleCloseTask() {
  if (!window.confirm('结束后学生将不能继续扫码签到，确认结束本次签到？')) {
    return
  }
  actionLoading.value = true
  try {
    await closeTask(selectedTaskId.value)
    showNotice('签到已结束')
    await loadDetail()
    await loadSessions()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    actionLoading.value = false
  }
}

async function review(kind, row, approved) {
  const label = approved ? '通过' : '驳回'
  if (!window.confirm(`确认${label} ${row.studentName} 的${kind === 'leave' ? '请假' : '补签'}申请？`)) {
    return
  }
  reviewingId.value = row.id
  try {
    if (kind === 'leave') {
      await reviewLeave(row.id, approved)
    } else {
      await reviewMakeup(row.id, approved)
    }
    showNotice(`申请已${label}`)
    await loadDetail()
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    reviewingId.value = null
  }
}

function openCreateSession() {
  createError.value = ''
  createOpen.value = true
  if (!sessionForm.roomId && classrooms.value.length) {
    sessionForm.roomId = classrooms.value[0].id
  }
}

async function submitSession() {
  createError.value = ''
  if (!sessionForm.sessionDate) {
    createError.value = '请选择上课日期'
    return
  }
  if (!sessionForm.startTime || !sessionForm.endTime) {
    createError.value = '请填写上课时间'
    return
  }
  if (!sessionForm.roomId) {
    createError.value = '请选择教室'
    return
  }
  if (!alignedToHalfHour(sessionForm.startTime) || !alignedToHalfHour(sessionForm.endTime)) {
    createError.value = '开始和结束时间需按 30 分钟对齐'
    return
  }
  if (sessionForm.startTime >= sessionForm.endTime) {
    createError.value = '结束时间必须晚于开始时间'
    return
  }

  creatingSession.value = true
  try {
    await createSession({
      courseClassId: classId.value,
      roomId: sessionForm.roomId,
      sessionDate: sessionForm.sessionDate,
      startTime: sessionForm.startTime,
      endTime: sessionForm.endTime
    })
    createOpen.value = false
    showNotice('课次已创建')
    await loadSessions()
  } catch (error) {
    createError.value = error.message
  } finally {
    creatingSession.value = false
  }
}

function showNotice(message) {
  notice.value = message
  if (noticeTimer) {
    clearTimeout(noticeTimer)
  }
  noticeTimer = setTimeout(() => {
    notice.value = ''
  }, 3000)
}

function todayString() {
  const now = new Date()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const day = String(now.getDate()).padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

function alignedToHalfHour(value) {
  const [hour, minute] = value.split(':').map(Number)
  return Number.isFinite(hour) && Number.isFinite(minute) && (hour * 60 + minute) % 30 === 0
}

function formatDate(value) {
  return value || '—'
}

function formatTime(value) {
  return value ? value.slice(0, 5) : '—'
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—'
}
</script>

<style scoped>
.attendance-page {
  max-width: 1360px;
  margin: 0 auto;
}

.page-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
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

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
}

.filter {
  display: flex;
  flex-direction: column;
  gap: 5px;
  font-size: 12px;
  color: var(--color-text-weak);
}

.filter select,
.field select,
.field input {
  height: 36px;
  min-width: 170px;
  padding: 0 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: #fff;
  color: var(--color-text);
  font-size: 13px;
  outline: none;
}

.filter select:focus,
.field select:focus,
.field input:focus {
  border-color: var(--color-primary);
}

.notice,
.error-banner {
  margin: 0 0 14px;
  padding: 10px 14px;
  border-radius: var(--radius);
  font-size: 13px;
}

.notice {
  background: #e8f7ee;
  color: #1e7b46;
}

.error-banner {
  background: #fdeceb;
  color: var(--color-danger);
}

.layout {
  display: grid;
  grid-template-columns: 360px minmax(0, 1fr);
  gap: 18px;
  align-items: start;
}

.panel {
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fff;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.panel-head h2,
.panel-head h3 {
  margin: 0;
  font-size: 15px;
}

.muted {
  color: var(--color-text-weak);
  font-size: 12px;
}

.placeholder {
  padding: 18px 8px;
  color: var(--color-text-weak);
  font-size: 13px;
  text-align: center;
}

.placeholder.large {
  padding: 80px 20px;
}

.session-list,
.roster-list,
.apply-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.session-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 12px 10px;
  border-bottom: 1px solid #eef0f3;
  border-radius: 8px;
}

.session-item.active {
  background: #f0f5ff;
}

.session-main {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.session-main strong {
  font-size: 13px;
}

.session-main span {
  font-size: 12px;
}

.session-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
}

.badge {
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 11px;
}

.badge.open {
  background: #e8f7ee;
  color: #1e7b46;
}

.badge.closed {
  background: #f1f2f4;
  color: var(--color-text-weak);
}

button.primary,
button.ghost,
button.danger {
  height: 34px;
  padding: 0 14px;
  border-radius: var(--radius);
  font-size: 13px;
}

button.small {
  height: 28px;
  padding: 0 10px;
  font-size: 12px;
}

button.primary {
  border: 1px solid var(--color-primary);
  background: var(--color-primary);
  color: #fff;
}

button.primary:hover:not(:disabled) {
  background: var(--color-primary-dark);
}

button.ghost {
  border: 1px solid var(--color-border);
  background: #fff;
  color: var(--color-text);
}

button.ghost:hover:not(:disabled) {
  border-color: var(--color-primary);
  color: var(--color-primary);
}

button.danger {
  border: 1px solid var(--color-danger);
  background: #fff;
  color: var(--color-danger);
}

button.danger:hover:not(:disabled) {
  background: #fdeceb;
}

.roster {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px dashed var(--color-border);
}

.roster-list {
  max-height: 240px;
  overflow: auto;
}

.roster-list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 7px 4px;
  font-size: 13px;
}

.detail-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid #eef0f3;
}

.detail-head h2 {
  margin: 0 0 6px;
  font-size: 17px;
}

.detail-head p {
  margin: 3px 0;
}

.detail-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}

.qr-row {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: 18px;
  margin: 18px 0;
}

.qr-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 14px;
  border: 1px solid #eef0f3;
  border-radius: 12px;
  background: #fbfcfe;
}

.qr-ended {
  width: 244px;
  height: 244px;
  display: flex;
  align-items: center;
  justify-content: center;
  border: 1px dashed var(--color-border);
  border-radius: 12px;
  color: var(--color-text-weak);
  font-size: 13px;
}

.qr-tip {
  margin: 0;
  font-size: 13px;
}

.qr-tip strong {
  color: var(--color-primary);
  font-size: 16px;
}

.qr-hint {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
}

.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(110px, 1fr));
  gap: 10px;
  align-content: start;
}

.stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 14px;
  border-radius: 10px;
  background: #f7f8fa;
}

.stat span {
  color: var(--color-text-weak);
  font-size: 12px;
}

.stat strong {
  font-size: 24px;
  line-height: 1;
}

.stat.normal strong {
  color: #1e7b46;
}

.stat.late strong {
  color: #b26a00;
}

.stat.absent strong {
  color: var(--color-danger);
}

.stat.leave strong {
  color: #6b4fd8;
}

.stat.makeup strong {
  color: #0b7a8a;
}

.block {
  margin-top: 18px;
}

.table-wrap {
  overflow: auto;
  border: 1px solid #eef0f3;
  border-radius: 10px;
}

table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
  white-space: nowrap;
}

th,
td {
  padding: 10px 12px;
  text-align: left;
  border-bottom: 1px solid #f0f2f5;
}

th {
  background: #fafbfc;
  color: var(--color-text-weak);
  font-weight: 500;
}

tr:last-child td {
  border-bottom: none;
}

.result {
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 12px;
}

.result.normal {
  background: #e8f7ee;
  color: #1e7b46;
}

.result.late {
  background: #fff4e5;
  color: #b26a00;
}

.result.absent {
  background: #fdeceb;
  color: var(--color-danger);
}

.result.leave {
  background: #efeafd;
  color: #6b4fd8;
}

.result.makeup {
  background: #e5f7f9;
  color: #0b7a8a;
}

.result.unsigned {
  background: #f1f2f4;
  color: var(--color-text-weak);
}

.applications {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(340px, 1fr));
  gap: 18px;
}

.apply-list li {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 4px;
  border-bottom: 1px solid #f0f2f5;
}

.apply-list li:last-child {
  border-bottom: none;
}

.apply-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.apply-main p {
  margin: 0;
  font-size: 13px;
  line-height: 1.5;
  word-break: break-all;
}

.apply-side {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
  flex: none;
}

.apply-status {
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 12px;
}

.apply-status.pending {
  background: #fff4e5;
  color: #b26a00;
}

.apply-status.approved {
  background: #e8f7ee;
  color: #1e7b46;
}

.apply-status.rejected {
  background: #f1f2f4;
  color: var(--color-text-weak);
}

.modal-mask {
  position: fixed;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: rgba(15, 23, 42, 0.45);
  z-index: 20;
}

.modal {
  width: 100%;
  max-width: 420px;
  padding: 24px;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 20px 48px rgba(15, 23, 42, 0.25);
}

.modal h2 {
  margin: 0 0 6px;
  font-size: 18px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-top: 16px;
  font-size: 13px;
  color: var(--color-text-weak);
}

.field select,
.field input {
  width: 100%;
}

.field-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 22px;
}

@media (max-width: 1100px) {
  .layout {
    grid-template-columns: 1fr;
  }

  .qr-row {
    grid-template-columns: 1fr;
  }

  .qr-card {
    justify-self: start;
  }
}

@media (max-width: 640px) {
  .page-head,
  .filters {
    align-items: stretch;
    flex-direction: column;
  }

  .filter select {
    width: 100%;
  }

  .detail-head {
    flex-direction: column;
  }
}
</style>
