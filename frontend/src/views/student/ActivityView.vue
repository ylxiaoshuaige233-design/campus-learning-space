<template>
  <StudentLayout>
    <section class="activity-page">
      <header class="page-head">
        <div>
          <h1>学习活动</h1>
          <p class="subtitle">浏览读书会、辅导讲座与学习交流，报名、签到并提交反馈</p>
        </div>
        <router-link class="link" to="/student">返回学生端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <div class="tabs">
        <button type="button" :class="{ active: tab === 'browse' }" @click="tab = 'browse'">可报名活动</button>
        <button type="button" :class="{ active: tab === 'mine' }" @click="tab = 'mine'">我的报名</button>
      </div>

      <template v-if="tab === 'browse'">
        <div class="filters">
          <label class="field">
            <span>类型</span>
            <select v-model="filters.activityType" @change="loadBrowse">
              <option value="">全部类型</option>
              <option value="READING">读书会</option>
              <option value="LECTURE">辅导讲座</option>
              <option value="EXCHANGE">学习交流</option>
            </select>
          </label>
          <label class="field grow">
            <span>关键词</span>
            <input v-model="filters.keyword" type="text" placeholder="搜索标题、说明或参与条件" @keyup.enter="loadBrowse" />
          </label>
          <button type="button" class="primary" @click="loadBrowse">查询</button>
        </div>

        <p v-if="loadingBrowse" class="muted">正在加载活动…</p>
        <div v-else-if="activities.length" class="activity-grid">
          <article v-for="item in activities" :key="item.id" class="activity-card">
            <div class="card-head">
              <strong>{{ item.title }}</strong>
              <span class="type" :class="item.activityType.toLowerCase()">{{ item.activityTypeText }}</span>
            </div>
            <p class="meta">{{ item.buildingName }} · {{ item.roomName }}</p>
            <p class="time">{{ formatDateTime(item.startTime) }} - {{ toHHmm(item.endTime) }}</p>
            <p class="meta">报名截止 {{ formatDateTime(item.enrollDeadline) }}</p>
            <p class="meta">已通过 {{ item.approvedCount }}/{{ item.capacity }} · 组织者 {{ item.organizerName }}</p>
            <p v-if="item.joinCondition" class="condition">参与条件：{{ item.joinCondition }}</p>
            <div class="card-foot">
              <span v-if="item.myEnrollmentStatus" class="status" :class="item.myEnrollmentStatus.toLowerCase()">
                {{ enrollmentText(item.myEnrollmentStatus) }}
              </span>
              <span v-else class="status enrolled-available">可报名</span>
              <button type="button" class="ghost" @click="openDetail(item.id)">查看详情</button>
            </div>
          </article>
        </div>
        <p v-else class="muted empty">暂无可报名活动</p>
      </template>

      <template v-else>
        <p v-if="loadingMine" class="muted">正在加载我的报名…</p>
        <div v-else-if="myActivities.length" class="activity-grid">
          <article v-for="item in myActivities" :key="item.id" class="activity-card">
            <div class="card-head">
              <strong>{{ item.title }}</strong>
              <span class="status" :class="item.myEnrollmentStatus.toLowerCase()">
                {{ enrollmentText(item.myEnrollmentStatus) }}
              </span>
            </div>
            <p class="meta">{{ item.buildingName }} · {{ item.roomName }}</p>
            <p class="time">{{ formatDateTime(item.startTime) }} - {{ toHHmm(item.endTime) }}</p>
            <p class="meta">活动状态 {{ item.statusText }} · 已通过 {{ item.approvedCount }}/{{ item.capacity }}</p>
            <p v-if="item.myEnrollmentRemark" class="reject">审核备注：{{ item.myEnrollmentRemark }}</p>
            <div class="card-foot">
              <span class="meta">组织者 {{ item.organizerName }}</span>
              <button type="button" class="ghost" @click="openDetail(item.id)">查看详情</button>
            </div>
          </article>
        </div>
        <p v-else class="muted empty">还没有报名活动</p>
      </template>
    </section>

    <div v-if="detail.visible" class="modal-mask" @click.self="closeDetail">
      <div class="modal">
        <header class="modal-head">
          <div>
            <h2>{{ detail.data?.title || '活动详情' }}</h2>
            <p class="modal-sub">
              {{ detail.data?.buildingName }} · {{ detail.data?.roomName }}
            </p>
          </div>
          <button type="button" class="close" @click="closeDetail">×</button>
        </header>

        <p v-if="detail.error" class="alert error">{{ detail.error }}</p>
        <p v-if="detail.loading" class="muted">正在加载活动…</p>

        <template v-if="detail.data">
          <div class="detail-head">
            <span class="type" :class="detail.data.activityType.toLowerCase()">{{ detail.data.activityTypeText }}</span>
            <span class="status" :class="detail.data.status.toLowerCase()">{{ detail.data.statusText }}</span>
          </div>

          <div class="info-grid">
            <span>时间</span>
            <strong>{{ formatDateTime(detail.data.startTime) }} - {{ toHHmm(detail.data.endTime) }}</strong>
            <span>报名截止</span>
            <strong>{{ formatDateTime(detail.data.enrollDeadline) }}</strong>
            <span>名额</span>
            <strong>已通过 {{ detail.data.approvedCount }}/{{ detail.data.capacity }}</strong>
            <span>组织者</span>
            <strong>{{ detail.data.organizerName }}</strong>
            <span>参与条件</span>
            <strong>{{ detail.data.joinCondition || '无' }}</strong>
            <span>活动说明</span>
            <strong>{{ detail.data.description || '无' }}</strong>
            <span>我的报名</span>
            <strong>
              {{ detail.data.myEnrollmentStatus ? enrollmentText(detail.data.myEnrollmentStatus) : '未报名' }}
              <em v-if="detail.data.myEnrollmentRemark">（{{ detail.data.myEnrollmentRemark }}）</em>
            </strong>
          </div>

          <section v-if="detail.data.signTask" class="block">
            <h3>活动签到</h3>
            <p class="meta">
              签到窗口 {{ formatDateTime(detail.data.signTask.openTime) }} -
              {{ toHHmm(detail.data.signTask.closeTime) }}
            </p>
            <p class="meta">
              状态 {{ detail.data.signTask.statusText }} · 已签到 {{ detail.data.signTask.signedCount }} 人
            </p>
            <p v-if="detail.data.mySigned" class="signed">你已完成签到</p>
          </section>

          <section class="block">
            <h3>活动反馈</h3>
            <p v-if="detail.data.myFeedbackContent" class="feedback-view">
              {{ detail.data.myFeedbackContent }}
            </p>
            <template v-else-if="detail.data.canFeedback">
              <textarea v-model="detail.feedbackContent" rows="3" maxlength="1000" placeholder="请填写你的活动反馈"></textarea>
              <button
                type="button"
                class="primary small"
                :disabled="detail.acting"
                @click="submitFeedback"
              >
                {{ detail.acting ? '提交中…' : '提交反馈' }}
              </button>
            </template>
            <p v-else class="muted">活动结束后可提交一次文字反馈</p>
          </section>

          <footer class="modal-foot">
            <button
              v-if="detail.data.canCancelEnrollment"
              type="button"
              class="danger"
              :disabled="detail.acting"
              @click="cancelEnrollment"
            >
              取消报名
            </button>
            <button
              v-if="detail.data.canEnroll"
              type="button"
              class="primary"
              :disabled="detail.acting"
              @click="enroll"
            >
              {{ detail.acting ? '处理中…' : '报名活动' }}
            </button>
            <button
              v-if="detail.data.canSign"
              type="button"
              class="primary"
              :disabled="detail.acting"
              @click="sign"
            >
              {{ detail.acting ? '处理中…' : '活动签到' }}
            </button>
            <button type="button" class="ghost" @click="closeDetail">关闭</button>
          </footer>
        </template>
      </div>
    </div>
  </StudentLayout>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import StudentLayout from '../../layouts/StudentLayout.vue'
import {
  cancelActivityEnrollment,
  enrollActivity,
  getActivityDetail,
  getActivityList,
  getMyEnrollments,
  signActivity,
  submitActivityFeedback
} from '../../api/activity'

const ENROLLMENT_TEXTS = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  CANCELLED: '已取消'
}

const tab = ref('browse')
const activities = ref([])
const myActivities = ref([])
const loadingBrowse = ref(false)
const loadingMine = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const filters = reactive({ activityType: '', keyword: '' })

const detail = reactive({
  visible: false,
  loading: false,
  data: null,
  error: '',
  acting: false,
  feedbackContent: ''
})

function toHHmm(value) {
  return value ? value.slice(11, 16) : ''
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function enrollmentText(status) {
  return ENROLLMENT_TEXTS[status] || status
}

async function loadBrowse() {
  errorMessage.value = ''
  loadingBrowse.value = true
  try {
    const params = {}
    if (filters.activityType) params.activityType = filters.activityType
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    const body = await getActivityList(params)
    activities.value = body.data || []
  } catch (error) {
    activities.value = []
    errorMessage.value = error.message
  } finally {
    loadingBrowse.value = false
  }
}

async function loadMine() {
  loadingMine.value = true
  try {
    const body = await getMyEnrollments()
    myActivities.value = body.data || []
  } catch (error) {
    myActivities.value = []
    errorMessage.value = error.message
  } finally {
    loadingMine.value = false
  }
}

async function openDetail(id) {
  detail.visible = true
  detail.loading = true
  detail.data = null
  detail.error = ''
  detail.feedbackContent = ''
  try {
    const body = await getActivityDetail(id)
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

async function refreshAfterAction(body) {
  detail.data = body.data
  detail.error = ''
  successMessage.value = body.message || '操作成功'
  await Promise.all([loadBrowse(), loadMine()])
}

async function enroll() {
  if (detail.acting) return
  detail.acting = true
  detail.error = ''
  try {
    const body = await enrollActivity(detail.data.id)
    await refreshAfterAction(body)
  } catch (error) {
    detail.error = error.message
  } finally {
    detail.acting = false
  }
}

async function cancelEnrollment() {
  if (detail.acting) return
  if (!window.confirm('确认取消报名吗？')) return
  detail.acting = true
  detail.error = ''
  try {
    const body = await cancelActivityEnrollment(detail.data.id)
    await refreshAfterAction(body)
  } catch (error) {
    detail.error = error.message
  } finally {
    detail.acting = false
  }
}

async function sign() {
  if (detail.acting) return
  detail.acting = true
  detail.error = ''
  try {
    const body = await signActivity(detail.data.id)
    await refreshAfterAction(body)
  } catch (error) {
    detail.error = error.message
  } finally {
    detail.acting = false
  }
}

async function submitFeedback() {
  if (detail.acting) return
  detail.error = ''
  if (!detail.feedbackContent.trim()) {
    detail.error = '请填写反馈内容'
    return
  }
  detail.acting = true
  try {
    const body = await submitActivityFeedback(detail.data.id, {
      content: detail.feedbackContent.trim()
    })
    await refreshAfterAction(body)
    detail.feedbackContent = ''
  } catch (error) {
    detail.error = error.message
  } finally {
    detail.acting = false
  }
}

onMounted(() => {
  loadBrowse()
  loadMine()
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
  margin-top: 8px;
}

.error-text,
.reject {
  color: #c0392b;
  font-size: 12px;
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

.condition {
  margin: 0 0 6px;
  padding: 6px 8px;
  border-radius: 6px;
  background: #f8fafc;
  color: var(--color-text-weak);
  font-size: 12px;
}

.card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 10px;
}

.status {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
}

.status.published,
.status.approved {
  background: #e9f7ef;
  color: #1e7e45;
}

.status.pending {
  background: #fff6e5;
  color: #b7791f;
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

.status.enrolled-available {
  background: #e8f0fe;
  color: var(--color-primary);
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
  max-width: 620px;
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

.detail-head {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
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

.info-grid em {
  color: #c0392b;
  font-style: normal;
  font-size: 12px;
}

.block {
  margin-top: 16px;
}

.block h3 {
  margin: 0 0 8px;
  font-size: 15px;
}

.block textarea {
  width: 100%;
  padding: 10px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  font-size: 14px;
  resize: vertical;
}

.signed {
  margin: 8px 0 0;
  padding: 8px 10px;
  border-radius: 8px;
  background: #e9f7ef;
  color: #1e7e45;
  font-size: 12px;
}

.feedback-view {
  margin: 0;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f8fafc;
  font-size: 13px;
  line-height: 1.6;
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
  .activity-grid {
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

  .modal-foot button {
    flex: 1;
  }
}
</style>
