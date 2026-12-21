<template>
  <TeacherLayout>
    <section class="activity-page">
      <header class="page-head">
        <div>
          <h1>学习活动</h1>
          <p class="subtitle">发布活动、审核报名、创建签到任务并查看反馈</p>
        </div>
        <router-link class="link" to="/teacher">返回教师端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <div class="toolbar">
        <label class="field inline">
          <span>状态</span>
          <select v-model="statusFilter" @change="loadList">
            <option value="">全部状态</option>
            <option value="PUBLISHED">已发布</option>
            <option value="CANCELLED">已取消</option>
            <option value="FINISHED">已结束</option>
          </select>
        </label>
        <button type="button" class="primary" @click="openCreate">发布活动</button>
      </div>

      <p v-if="loading" class="muted">正在加载活动…</p>

      <div v-else-if="activities.length" class="activity-grid">
        <article v-for="item in activities" :key="item.id" class="activity-card">
          <div class="card-head">
            <strong>{{ item.title }}</strong>
            <span class="type" :class="item.activityType.toLowerCase()">{{ item.activityTypeText }}</span>
          </div>
          <p class="meta">{{ item.buildingName }} · {{ item.roomName }}</p>
          <p class="time">{{ formatDateTime(item.startTime) }} - {{ toHHmm(item.endTime) }}</p>
          <p class="meta">报名截止 {{ formatDateTime(item.enrollDeadline) }}</p>
          <p class="meta">已通过 {{ item.approvedCount }}/{{ item.capacity }} · 待审核 {{ item.pendingCount }}</p>
          <p class="meta">签到 {{ item.signedCount }} · 反馈 {{ item.feedbackCount }}</p>
          <div class="card-foot">
            <span class="status" :class="item.status.toLowerCase()">{{ item.statusText }}</span>
            <button type="button" class="ghost" @click="openManage(item)">管理</button>
          </div>
        </article>
      </div>
      <p v-else class="muted empty">还没有发布活动</p>
    </section>

    <!-- 发布活动 -->
    <div v-if="create.visible" class="modal-mask" @click.self="closeCreate">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>发布学习活动</h2>
            <p class="modal-sub">发布后立即生效并占用所选房间时段</p>
          </div>
          <button type="button" class="close" @click="closeCreate">×</button>
        </header>

        <p v-if="create.error" class="alert error">{{ create.error }}</p>

        <div class="form-grid">
          <label class="field span-2">
            <span>活动标题</span>
            <input v-model="create.form.title" type="text" maxlength="128" placeholder="如：数据结构学习交流" />
          </label>
          <label class="field">
            <span>活动类型</span>
            <select v-model="create.form.activityType">
              <option value="READING">读书会</option>
              <option value="LECTURE">辅导讲座</option>
              <option value="EXCHANGE">学习交流</option>
            </select>
          </label>
          <label class="field">
            <span>楼栋</span>
            <select v-model="create.form.buildingId" @change="loadFormRooms">
              <option v-for="building in buildings" :key="building.id" :value="building.id">
                {{ building.name }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>房间</span>
            <select v-model="create.form.roomId">
              <option v-for="room in formRooms" :key="room.id" :value="room.id">
                {{ room.roomName }}（{{ room.capacity }} 人）
              </option>
            </select>
          </label>
          <label class="field">
            <span>活动日期</span>
            <input v-model="create.form.date" type="date" :min="today" />
          </label>
          <label class="field">
            <span>开始时间</span>
            <select v-model="create.form.startTime">
              <option v-for="time in START_OPTIONS" :key="time" :value="time">{{ time }}</option>
            </select>
          </label>
          <label class="field">
            <span>结束时间</span>
            <select v-model="create.form.endTime">
              <option v-for="time in END_OPTIONS" :key="time" :value="time">{{ time }}</option>
            </select>
          </label>
          <label class="field">
            <span>人数上限</span>
            <input
              v-model.number="create.form.capacity"
              type="number"
              min="1"
              :max="selectedRoom ? selectedRoom.capacity : 999"
            />
          </label>
          <label class="field">
            <span>报名截止日期</span>
            <input v-model="create.form.deadlineDate" type="date" :min="today" />
          </label>
          <label class="field">
            <span>报名截止时间</span>
            <select v-model="create.form.deadlineTime">
              <option v-for="time in START_OPTIONS" :key="time" :value="time">{{ time }}</option>
            </select>
          </label>
          <label class="field span-2">
            <span>参与条件（可选）</span>
            <input v-model="create.form.joinCondition" type="text" maxlength="255" placeholder="如：已学习前六章" />
          </label>
          <label class="field span-2">
            <span>活动说明（可选）</span>
            <textarea v-model="create.form.description" rows="3" maxlength="1000"></textarea>
          </label>
          <p class="rule-tip span-2">
            时间粒度 30 分钟，活动须在 08:00–22:00 内，单次不超过 4 小时，最多提前 30 天。
          </p>
        </div>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="create.submitting" @click="closeCreate">取消</button>
          <button type="button" class="primary" :disabled="create.submitting" @click="submitCreate">
            {{ create.submitting ? '发布中…' : '确认发布' }}
          </button>
        </footer>
      </div>
    </div>

    <!-- 活动管理 -->
    <div v-if="manage.visible" class="modal-mask" @click.self="closeManage">
      <div class="modal modal-wide">
        <header class="modal-head">
          <div>
            <h2>{{ manage.data?.activity?.title || '活动管理' }}</h2>
            <p class="modal-sub">
              {{ manage.data?.activity?.buildingName }} · {{ manage.data?.activity?.roomName }}
            </p>
          </div>
          <button type="button" class="close" @click="closeManage">×</button>
        </header>

        <p v-if="manage.error" class="alert error">{{ manage.error }}</p>
        <p v-if="manage.loading" class="muted">正在加载活动详情…</p>

        <template v-if="manage.data">
          <div class="info-grid">
            <span>类型</span>
            <strong>{{ manage.data.activity.activityTypeText }}</strong>
            <span>时间</span>
            <strong>{{ formatDateTime(manage.data.activity.startTime) }} - {{ toHHmm(manage.data.activity.endTime) }}</strong>
            <span>报名截止</span>
            <strong>{{ formatDateTime(manage.data.activity.enrollDeadline) }}</strong>
            <span>参与条件</span>
            <strong>{{ manage.data.activity.joinCondition || '无' }}</strong>
            <span>说明</span>
            <strong>{{ manage.data.activity.description || '无' }}</strong>
          </div>

          <div class="stats">
            <div><strong>{{ manage.data.activity.approvedCount }}</strong><span>已通过</span></div>
            <div><strong>{{ manage.data.activity.pendingCount }}</strong><span>待审核</span></div>
            <div><strong>{{ manage.data.activity.signedCount }}</strong><span>已签到</span></div>
            <div><strong>{{ manage.data.activity.feedbackCount }}</strong><span>反馈</span></div>
          </div>

          <section class="block">
            <div class="block-head">
              <h3>报名名单</h3>
              <span class="tip">人数上限 {{ manage.data.activity.capacity }}</span>
            </div>
            <p v-if="!manage.data.enrollments.length" class="muted">暂无报名</p>
            <div v-else class="enroll-list">
              <div v-for="row in manage.data.enrollments" :key="row.id" class="enroll-row">
                <div class="enroll-main">
                  <strong>{{ row.studentName }}<small>{{ row.studentNo }}</small></strong>
                  <span class="status" :class="row.status.toLowerCase()">{{ row.statusText }}</span>
                  <span class="meta">报名 {{ formatDateTime(row.applyTime) }}</span>
                  <span v-if="row.reviewRemark" class="meta">备注：{{ row.reviewRemark }}</span>
                </div>
                <div v-if="row.status === 'PENDING'" class="enroll-actions">
                  <button type="button" class="ghost small" :disabled="manage.reviewing === row.id" @click="review(row, false)">
                    驳回
                  </button>
                  <button type="button" class="primary small" :disabled="manage.reviewing === row.id" @click="review(row, true)">
                    通过
                  </button>
                </div>
              </div>
            </div>
          </section>

          <section class="block">
            <div class="block-head">
              <h3>活动签到</h3>
            </div>
            <template v-if="manage.data.signTask">
              <p class="meta">
                签到窗口 {{ formatDateTime(manage.data.signTask.openTime) }} -
                {{ toHHmm(manage.data.signTask.closeTime) }}
              </p>
              <p class="meta">
                状态 {{ manage.data.signTask.statusText }} · 已签到 {{ manage.data.signTask.signedCount }} 人
              </p>
            </template>
            <template v-else>
              <div class="task-form">
                <label class="field">
                  <span>签到开始</span>
                  <input v-model="manage.taskOpen" type="datetime-local" />
                </label>
                <label class="field">
                  <span>签到结束</span>
                  <input v-model="manage.taskClose" type="datetime-local" />
                </label>
                <button type="button" class="primary" :disabled="manage.taskSubmitting" @click="submitSignTask">
                  {{ manage.taskSubmitting ? '创建中…' : '创建签到任务' }}
                </button>
              </div>
              <p class="rule-tip">签到开始不早于活动开始前 30 分钟，结束不晚于活动结束。</p>
            </template>
          </section>

          <section class="block">
            <div class="block-head">
              <h3>活动反馈</h3>
            </div>
            <p v-if="!manage.data.feedbacks.length" class="muted">暂无反馈</p>
            <div v-else class="feedback-list">
              <div v-for="row in manage.data.feedbacks" :key="row.id" class="feedback-row">
                <strong>{{ row.studentName }}<small>{{ row.studentNo }}</small></strong>
                <p>{{ row.content }}</p>
                <span class="meta">{{ formatDateTime(row.createdAt) }}</span>
              </div>
            </div>
          </section>

          <footer class="modal-foot">
            <button
              v-if="manage.data.activity.canCancel"
              type="button"
              class="danger"
              :disabled="manage.cancelling"
              @click="cancelCurrent"
            >
              {{ manage.cancelling ? '取消中…' : '取消活动' }}
            </button>
            <button type="button" class="ghost" @click="closeManage">关闭</button>
          </footer>
        </template>
      </div>
    </div>
  </TeacherLayout>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import TeacherLayout from '../../layouts/TeacherLayout.vue'
import { getBuildings, getRooms } from '../../api/seat'
import {
  cancelActivity,
  createActivitySignTask,
  getActivityManage,
  getMyActivities,
  publishActivity,
  reviewActivityEnrollment
} from '../../api/activity'

const START_OPTIONS = []
const END_OPTIONS = []
for (let minutes = 8 * 60; minutes <= 22 * 60; minutes += 30) {
  const text = `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`
  if (minutes < 22 * 60) START_OPTIONS.push(text)
  if (minutes > 8 * 60) END_OPTIONS.push(text)
}

const activities = ref([])
const buildings = ref([])
const formRooms = ref([])
const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const statusFilter = ref('')

const create = reactive({
  visible: false,
  error: '',
  submitting: false,
  form: {
    title: '',
    activityType: 'EXCHANGE',
    buildingId: '',
    roomId: '',
    date: '',
    startTime: '14:00',
    endTime: '16:00',
    capacity: 10,
    deadlineDate: '',
    deadlineTime: '12:00',
    joinCondition: '',
    description: ''
  }
})

const manage = reactive({
  visible: false,
  loading: false,
  error: '',
  data: null,
  reviewing: null,
  taskOpen: '',
  taskClose: '',
  taskSubmitting: false,
  cancelling: false
})

const today = computed(() => toISODate(new Date()))
const selectedRoom = computed(() => formRooms.value.find((room) => room.id === create.form.roomId) || null)

function toISODate(value) {
  return `${value.getFullYear()}-${String(value.getMonth() + 1).padStart(2, '0')}-${String(value.getDate()).padStart(2, '0')}`
}

function toHHmm(value) {
  return value ? value.slice(11, 16) : ''
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function toDateTimeInput(value) {
  return value ? value.slice(0, 16) : ''
}

function shiftDateTime(value, minutes) {
  const date = new Date(value)
  date.setMinutes(date.getMinutes() + minutes)
  return `${toISODate(date)}T${String(date.getHours()).padStart(2, '0')}:${String(date.getMinutes()).padStart(2, '0')}`
}

async function loadBuildings() {
  try {
    const body = await getBuildings()
    buildings.value = body.data || []
  } catch (error) {
    buildings.value = []
  }
}

async function loadFormRooms() {
  if (!create.form.buildingId) {
    formRooms.value = []
    create.form.roomId = ''
    return
  }
  try {
    const body = await getRooms({ buildingId: create.form.buildingId })
    formRooms.value = (body.data || []).filter((room) => room.roomType !== 'STUDY' && room.status === 'OPEN')
    if (!formRooms.value.some((room) => room.id === create.form.roomId)) {
      create.form.roomId = formRooms.value[0]?.id || ''
      if (formRooms.value[0]) {
        create.form.capacity = Math.min(create.form.capacity, formRooms.value[0].capacity)
      }
    }
  } catch (error) {
    formRooms.value = []
  }
}

async function loadList() {
  errorMessage.value = ''
  loading.value = true
  try {
    const params = {}
    if (statusFilter.value) params.status = statusFilter.value
    const body = await getMyActivities(params)
    activities.value = body.data || []
  } catch (error) {
    activities.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

async function openCreate() {
  errorMessage.value = ''
  successMessage.value = ''
  create.error = ''
  create.visible = true
  const tomorrow = new Date(Date.now() + 86400000)
  create.form.title = ''
  create.form.activityType = 'EXCHANGE'
  create.form.date = toISODate(tomorrow)
  create.form.deadlineDate = toISODate(tomorrow)
  create.form.startTime = '14:00'
  create.form.endTime = '16:00'
  create.form.deadlineTime = '12:00'
  create.form.capacity = 10
  create.form.joinCondition = ''
  create.form.description = ''
  create.form.buildingId = buildings.value[0]?.id || ''
  create.form.roomId = ''
  await loadFormRooms()
}

function closeCreate() {
  if (create.submitting) return
  create.visible = false
}

async function submitCreate() {
  if (create.submitting) return
  create.error = ''
  const form = create.form
  if (!form.title.trim()) {
    create.error = '请填写活动标题'
    return
  }
  if (!form.roomId || !selectedRoom.value) {
    create.error = '请选择房间'
    return
  }
  if (!form.date || !form.deadlineDate) {
    create.error = '请选择活动日期和报名截止日期'
    return
  }
  if (form.endTime <= form.startTime) {
    create.error = '活动结束时间必须晚于开始时间'
    return
  }
  const start = new Date(`${form.date}T${form.startTime}:00`)
  const end = new Date(`${form.date}T${form.endTime}:00`)
  const deadline = new Date(`${form.deadlineDate}T${form.deadlineTime}:00`)
  if (start <= new Date()) {
    create.error = '活动开始时间必须晚于当前时间'
    return
  }
  if ((end - start) / 60000 > 240) {
    create.error = '单次活动不能超过 4 小时'
    return
  }
  if (deadline <= new Date() || deadline >= start) {
    create.error = '报名截止时间必须晚于当前时间且早于活动开始'
    return
  }
  if (!form.capacity || form.capacity < 1 || form.capacity > selectedRoom.value.capacity) {
    create.error = `人数上限必须在 1 到 ${selectedRoom.value.capacity} 之间`
    return
  }

  create.submitting = true
  try {
    const body = await publishActivity({
      title: form.title.trim(),
      activityType: form.activityType,
      roomId: form.roomId,
      startTime: `${form.date}T${form.startTime}:00`,
      endTime: `${form.date}T${form.endTime}:00`,
      capacity: form.capacity,
      enrollDeadline: `${form.deadlineDate}T${form.deadlineTime}:00`,
      joinCondition: form.joinCondition.trim(),
      description: form.description.trim()
    })
    successMessage.value = body.message || '活动发布成功'
    create.visible = false
    await loadList()
  } catch (error) {
    create.error = error.message
  } finally {
    create.submitting = false
  }
}

async function openManage(item) {
  manage.visible = true
  manage.loading = true
  manage.error = ''
  manage.data = null
  manage.reviewing = null
  try {
    const body = await getActivityManage(item.id)
    manage.data = body.data
    const activity = manage.data.activity
    if (!manage.data.signTask) {
      manage.taskOpen = toDateTimeInput(shiftDateTime(activity.startTime, -30))
      const closeAt = shiftDateTime(activity.startTime, 60)
      manage.taskClose = toDateTimeInput(closeAt > activity.endTime ? activity.endTime : closeAt)
    }
  } catch (error) {
    manage.error = error.message
  } finally {
    manage.loading = false
  }
}

function closeManage() {
  if (manage.reviewing || manage.taskSubmitting || manage.cancelling) return
  manage.visible = false
}

async function refreshManage() {
  if (!manage.data) return
  const body = await getActivityManage(manage.data.activity.id)
  manage.data = body.data
}

async function review(row, approved) {
  if (manage.reviewing) return
  let remark = ''
  if (approved) {
    if (!window.confirm(`确认通过 ${row.studentName} 的报名吗？`)) return
  } else {
    const input = window.prompt('请输入驳回备注（可留空）', '')
    if (input === null) return
    remark = input
  }
  manage.reviewing = row.id
  manage.error = ''
  successMessage.value = ''
  try {
    const body = await reviewActivityEnrollment(manage.data.activity.id, row.id, { approved, remark })
    manage.data = body.data
    successMessage.value = body.message || '审核完成'
    await loadList()
  } catch (error) {
    manage.error = error.message
  } finally {
    manage.reviewing = null
  }
}

async function submitSignTask() {
  if (manage.taskSubmitting) return
  manage.error = ''
  successMessage.value = ''
  if (!manage.taskOpen || !manage.taskClose) {
    manage.error = '请选择签到开始和结束时间'
    return
  }
  if (manage.taskClose <= manage.taskOpen) {
    manage.error = '签到结束时间必须晚于开始时间'
    return
  }
  manage.taskSubmitting = true
  try {
    const body = await createActivitySignTask(manage.data.activity.id, {
      openTime: `${manage.taskOpen}:00`,
      closeTime: `${manage.taskClose}:00`
    })
    successMessage.value = body.message || '签到任务已创建'
    await refreshManage()
    await loadList()
  } catch (error) {
    manage.error = error.message
  } finally {
    manage.taskSubmitting = false
  }
}

async function cancelCurrent() {
  if (manage.cancelling) return
  if (!window.confirm('确认取消该活动吗？取消后会释放房间占用。')) return
  manage.cancelling = true
  manage.error = ''
  successMessage.value = ''
  try {
    const body = await cancelActivity(manage.data.activity.id)
    successMessage.value = body.message || '活动已取消'
    manage.visible = false
    await loadList()
  } catch (error) {
    manage.error = error.message
  } finally {
    manage.cancelling = false
  }
}

onMounted(async () => {
  await loadBuildings()
  await loadList()
})
</script>

<style scoped>
.activity-page {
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

.toolbar {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  font-size: 12px;
  color: var(--color-text-weak);
}

.field.inline {
  flex-direction: row;
  align-items: center;
  gap: 8px;
}

.field input,
.field select,
.field textarea {
  height: 38px;
  min-width: 150px;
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

.primary:disabled,
.ghost:disabled,
.danger:disabled {
  opacity: 0.6;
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

.activity-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 14px;
}

.activity-card {
  display: flex;
  flex-direction: column;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.activity-card:hover {
  border-color: var(--color-primary);
  box-shadow: 0 6px 18px rgba(47, 111, 237, 0.08);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 8px;
}

.type {
  padding: 2px 8px;
  border-radius: 10px;
  background: #e8f0fe;
  color: var(--color-primary);
  font-size: 12px;
  white-space: nowrap;
}

.type.lecture {
  background: #fdf1e3;
  color: #b7791f;
}

.type.exchange {
  background: #e9f7ef;
  color: #1e7e45;
}

.meta {
  margin: 0 0 6px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.time {
  margin: 0 0 6px;
  font-size: 14px;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
}

.status {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
}

.status.published {
  background: #e9f7ef;
  color: #1e7e45;
}

.status.cancelled,
.status.finished {
  background: #f2f3f5;
  color: #8b929c;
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

.modal-wide {
  max-width: 780px;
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

.form-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.form-grid .field input,
.form-grid .field select {
  width: 100%;
}

.span-2 {
  grid-column: span 2;
}

.rule-tip {
  margin: 0;
  color: var(--color-text-weak);
  font-size: 12px;
  line-height: 1.6;
}

.modal-foot {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 18px;
  border-top: 1px solid var(--color-border);
  padding-top: 16px;
}

.info-grid {
  display: grid;
  grid-template-columns: 80px 1fr;
  gap: 8px 12px;
  padding: 12px;
  border-radius: 10px;
  background: #f8fafc;
  font-size: 13px;
}

.info-grid span {
  color: var(--color-text-weak);
}

.stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin: 14px 0;
}

.stats div {
  padding: 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  text-align: center;
}

.stats strong {
  display: block;
  font-size: 18px;
}

.stats span {
  color: var(--color-text-weak);
  font-size: 12px;
}

.block {
  margin-top: 16px;
}

.block-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.block-head h3 {
  margin: 0;
  font-size: 15px;
}

.tip {
  color: var(--color-text-weak);
  font-size: 12px;
}

.enroll-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.enroll-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
}

.enroll-main {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.enroll-main small,
.feedback-row small {
  margin-left: 8px;
  color: var(--color-text-weak);
  font-weight: normal;
  font-size: 12px;
}

.enroll-actions {
  display: flex;
  gap: 8px;
  flex: none;
}

.task-form {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: 12px;
}

.task-form .field input {
  min-width: 200px;
}

.feedback-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.feedback-row {
  padding: 10px 12px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
}

.feedback-row p {
  margin: 6px 0;
  font-size: 13px;
  line-height: 1.6;
}

@media (max-width: 640px) {
  .toolbar {
    flex-direction: column;
    align-items: stretch;
  }

  .activity-grid {
    grid-template-columns: 1fr;
  }

  .form-grid {
    grid-template-columns: 1fr;
  }

  .span-2 {
    grid-column: span 1;
  }

  .stats {
    grid-template-columns: repeat(2, 1fr);
  }

  .enroll-row {
    flex-direction: column;
    align-items: stretch;
  }

  .enroll-actions button {
    flex: 1;
  }

  .task-form {
    flex-direction: column;
    align-items: stretch;
  }

  .task-form .field input {
    width: 100%;
  }

  .modal-foot {
    flex-wrap: wrap;
  }
}
</style>
