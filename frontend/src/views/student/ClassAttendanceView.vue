<template>
  <StudentLayout>
    <section class="attendance-page">
      <header class="page-head">
        <div>
          <h1>课堂扫码签到</h1>
          <p class="subtitle">查看待签到任务、签到记录，并提交请假或补签申请</p>
        </div>
        <button type="button" class="ghost" :disabled="loading" @click="load">
          {{ loading ? '刷新中…' : '刷新' }}
        </button>
      </header>

      <p v-if="notice" class="notice">{{ notice }}</p>
      <p v-if="errorMessage" class="error-banner">{{ errorMessage }}</p>

      <section class="block">
        <h2>我的课程</h2>
        <div v-if="!data.courses.length" class="placeholder">暂未加入任何课程教学班</div>
        <div v-else class="course-list">
          <div v-for="course in data.courses" :key="course.classId" class="course-card">
            <strong>{{ course.courseName }}</strong>
            <span>{{ course.className }}</span>
            <span class="muted">{{ course.semester }} · {{ course.studentCount }} 人</span>
          </div>
        </div>
      </section>

      <section class="block">
        <div class="block-head">
          <h2>待签到任务</h2>
          <span class="muted">使用手机扫描教师二维码完成签到</span>
        </div>
        <div v-if="!data.pendingTasks.length" class="placeholder">当前没有待签到任务</div>
        <div v-else class="task-list">
          <article v-for="task in data.pendingTasks" :key="task.taskId" class="task-card">
            <div class="task-main">
              <strong>{{ task.courseName }} · {{ task.className }}</strong>
              <span class="muted">
                {{ task.sessionDate }} {{ formatTime(task.startTime) }} - {{ formatTime(task.endTime) }}
                · {{ task.roomName }}
              </span>
              <span class="muted">
                签到开放 {{ formatDateTime(task.openTime) }} 至 {{ formatDateTime(task.closeTime) }}
              </span>
              <span v-if="task.resultStatus === 'LEAVE'" class="hint">
                你已请假；若实际到场扫码，出勤状态会更新为正常或迟到
              </span>
            </div>
            <div class="task-actions">
              <span class="badge open">{{ task.statusText }}</span>
              <span v-if="task.resultStatus" :class="['result', task.resultStatus.toLowerCase()]">
                {{ task.resultText }}
              </span>
              <button
                v-else
                type="button"
                class="ghost small"
                @click="openApply('leave', task.taskId, task.courseName)"
              >
                申请请假
              </button>
            </div>
          </article>
        </div>
      </section>

      <section class="block">
        <h2>我的签到记录</h2>
        <div v-if="!data.records.length" class="placeholder">暂无签到记录</div>
        <div v-else class="table-wrap">
          <table>
            <thead>
              <tr>
                <th>课程</th>
                <th>上课时间</th>
                <th>出勤状态</th>
                <th>签到时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="record in data.records" :key="record.taskId">
                <td>
                  {{ record.courseName }}
                  <span class="muted">· {{ record.className }}</span>
                </td>
                <td>{{ record.sessionDate }} {{ formatTime(record.startTime) }} - {{ formatTime(record.endTime) }}</td>
                <td>
                  <span :class="['result', (record.resultStatus || 'unsigned').toLowerCase()]">
                    {{ record.resultText || '未记录' }}
                  </span>
                </td>
                <td>{{ formatDateTime(record.signTime) }}</td>
                <td class="actions">
                  <button
                    v-if="record.resultStatus === 'ABSENT'"
                    type="button"
                    class="ghost small"
                    @click="openApply('leave', record.taskId, record.courseName)"
                  >
                    申请请假
                  </button>
                  <button
                    v-if="record.resultStatus === 'ABSENT' && record.taskStatus === 'CLOSED'"
                    type="button"
                    class="primary small"
                    @click="openApply('makeup', record.taskId, record.courseName)"
                  >
                    申请补签
                  </button>
                  <span v-if="record.resultStatus !== 'ABSENT'" class="muted">—</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>

      <div class="applications">
        <section class="block">
          <h2>我的请假申请</h2>
          <div v-if="!data.leaves.length" class="placeholder">暂无请假申请</div>
          <ul v-else class="apply-list">
            <li v-for="row in data.leaves" :key="row.id">
              <div>
                <strong>{{ row.courseName }}</strong>
                <span class="muted">{{ row.sessionDate }}</span>
                <p>{{ row.reason }}</p>
                <span class="muted">{{ formatDateTime(row.createdAt) }}</span>
                <p v-if="row.reviewRemark" class="muted">审核备注：{{ row.reviewRemark }}</p>
              </div>
              <span :class="['apply-status', row.status.toLowerCase()]">{{ row.statusText }}</span>
            </li>
          </ul>
        </section>

        <section class="block">
          <h2>我的补签申请</h2>
          <div v-if="!data.makeups.length" class="placeholder">暂无补签申请</div>
          <ul v-else class="apply-list">
            <li v-for="row in data.makeups" :key="row.id">
              <div>
                <strong>{{ row.courseName }}</strong>
                <span class="muted">{{ row.sessionDate }}</span>
                <p>{{ row.reason }}</p>
                <span class="muted">{{ formatDateTime(row.createdAt) }}</span>
                <p v-if="row.reviewRemark" class="muted">审核备注：{{ row.reviewRemark }}</p>
              </div>
              <span :class="['apply-status', row.status.toLowerCase()]">{{ row.statusText }}</span>
            </li>
          </ul>
        </section>
      </div>

      <div v-if="applyOpen" class="modal-mask" @click.self="applyOpen = false">
        <div class="modal">
          <h2>{{ applyKind === 'leave' ? '申请请假' : '申请补签' }}</h2>
          <p class="muted">{{ applyCourse }}</p>
          <label class="field">
            <span>申请原因</span>
            <textarea v-model="applyReason" rows="4" maxlength="500" placeholder="请填写具体原因"></textarea>
          </label>
          <p v-if="applyError" class="error-banner">{{ applyError }}</p>
          <div class="modal-actions">
            <button type="button" class="ghost" @click="applyOpen = false">取消</button>
            <button type="button" class="primary" :disabled="submitting" @click="submitApply">
              {{ submitting ? '提交中…' : '提交申请' }}
            </button>
          </div>
        </div>
      </div>
    </section>
  </StudentLayout>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import StudentLayout from '../../layouts/StudentLayout.vue'
import { applyLeave, applyMakeup, getMyAttendance } from '../../api/attendance'

const data = reactive({
  courses: [],
  pendingTasks: [],
  records: [],
  leaves: [],
  makeups: []
})

const loading = ref(false)
const notice = ref('')
const errorMessage = ref('')
let noticeTimer = null

const applyOpen = ref(false)
const applyKind = ref('leave')
const applyTaskId = ref(null)
const applyCourse = ref('')
const applyReason = ref('')
const applyError = ref('')
const submitting = ref(false)

onMounted(load)

async function load() {
  loading.value = true
  errorMessage.value = ''
  try {
    const body = await getMyAttendance()
    data.courses = body.data.courses || []
    data.pendingTasks = body.data.pendingTasks || []
    data.records = body.data.records || []
    data.leaves = body.data.leaves || []
    data.makeups = body.data.makeups || []
  } catch (error) {
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function openApply(kind, taskId, courseName) {
  applyKind.value = kind
  applyTaskId.value = taskId
  applyCourse.value = courseName
  applyReason.value = ''
  applyError.value = ''
  applyOpen.value = true
}

async function submitApply() {
  applyError.value = ''
  if (!applyReason.value.trim()) {
    applyError.value = '请填写申请原因'
    return
  }
  submitting.value = true
  try {
    if (applyKind.value === 'leave') {
      await applyLeave(applyTaskId.value, applyReason.value.trim())
    } else {
      await applyMakeup(applyTaskId.value, applyReason.value.trim())
    }
    applyOpen.value = false
    showNotice('申请已提交，等待教师审核')
    await load()
  } catch (error) {
    applyError.value = error.message
  } finally {
    submitting.value = false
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

function formatTime(value) {
  return value ? value.slice(0, 5) : '—'
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—'
}
</script>

<style scoped>
.attendance-page {
  max-width: 1080px;
  margin: 0 auto;
}

.page-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}

h1 {
  margin: 0 0 6px;
  font-size: 22px;
}

h2 {
  margin: 0 0 12px;
  font-size: 16px;
}

.subtitle {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 13px;
}

.block {
  margin-bottom: 20px;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 12px;
  background: #fff;
}

.block-head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}

.block-head h2 {
  margin: 0;
}

.muted {
  color: var(--color-text-weak);
  font-size: 12px;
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

.placeholder {
  padding: 18px 8px;
  color: var(--color-text-weak);
  font-size: 13px;
  text-align: center;
}

.course-list {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 12px;
}

.course-card {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 14px;
  border: 1px solid #eef0f3;
  border-radius: 10px;
  background: #fbfcfe;
}

.task-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.task-card {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px;
  border: 1px solid #eef0f3;
  border-radius: 10px;
}

.task-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.task-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.hint {
  color: #6b4fd8;
  font-size: 12px;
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

button.primary,
button.ghost {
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

td.actions {
  display: flex;
  gap: 8px;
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

.applications {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
  gap: 16px;
}

.apply-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.apply-list li {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid #f0f2f5;
}

.apply-list li:last-child {
  border-bottom: none;
}

.apply-list p {
  margin: 4px 0;
  font-size: 13px;
  line-height: 1.5;
  word-break: break-all;
}

.apply-status {
  flex: none;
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

.field textarea {
  width: 100%;
  padding: 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  font-family: inherit;
  font-size: 13px;
  resize: vertical;
  outline: none;
}

.field textarea:focus {
  border-color: var(--color-primary);
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 20px;
}

@media (max-width: 640px) {
  .page-head {
    align-items: stretch;
    flex-direction: column;
  }

  .task-card {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
