<template>
  <AdminLayout>
    <section class="announcement-admin">
      <header class="page-head">
        <div>
          <h1>公告管理</h1>
          <p class="subtitle">撰写校园公告，控制发布与下架，师生端仅能看到已发布内容</p>
        </div>
        <router-link class="link" to="/admin">返回管理员端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <div class="status-strip">
        <button
          v-for="option in statusOptions"
          :key="option.value"
          type="button"
          class="status-chip"
          :class="{ active: filters.status === option.value }"
          @click="setStatus(option.value)"
        >
          {{ option.label }}
        </button>
        <div class="strip-actions">
          <label class="search">
            <input
              v-model="filters.keyword"
              type="text"
              placeholder="搜索标题或正文"
              @keyup.enter="loadList"
            />
          </label>
          <button type="button" class="ghost" :disabled="loading" @click="loadList">查询</button>
          <button type="button" class="primary" @click="openCreate">新建公告</button>
        </div>
      </div>

      <p v-if="loading" class="muted">正在加载公告…</p>
      <div v-else-if="items.length" class="card-list">
        <article v-for="item in items" :key="item.id" class="announcement-card">
          <div class="card-head">
            <div class="title-line">
              <span class="badge" :class="statusClass(item.status)">{{ item.statusText }}</span>
              <h3>{{ item.title }}</h3>
            </div>
            <span class="time">{{ item.publishTime ? formatDateTime(item.publishTime) : '尚未发布' }}</span>
          </div>

          <p class="preview">{{ item.content }}</p>

          <div class="card-foot">
            <div class="meta">
              <span>发布人：{{ item.publisherName || '管理员' }}</span>
              <span>公告 #{{ item.id }}</span>
            </div>
            <div class="actions">
              <button type="button" class="ghost tiny" @click="openPreview(item)">预览</button>
              <button
                v-if="item.status !== 'PUBLISHED'"
                type="button"
                class="ghost tiny"
                @click="openEdit(item)"
              >
                编辑
              </button>
              <button
                v-if="item.status !== 'PUBLISHED'"
                type="button"
                class="primary tiny"
                :disabled="actingId === item.id"
                @click="publish(item)"
              >
                {{ item.status === 'WITHDRAWN' ? '重新发布' : '发布' }}
              </button>
              <button
                v-if="item.status === 'PUBLISHED'"
                type="button"
                class="danger tiny"
                :disabled="actingId === item.id"
                @click="withdraw(item)"
              >
                下架
              </button>
            </div>
          </div>
        </article>
      </div>
      <p v-else class="muted empty">暂无符合条件的公告，点击「新建公告」开始撰写</p>

      <!-- 编辑 / 新建 -->
      <div v-if="editor.visible" class="modal-mask" @click.self="closeEditor">
        <div class="modal">
          <header class="modal-head">
            <div>
              <h2>{{ editor.id ? '编辑公告' : '新建公告' }}</h2>
              <p class="modal-sub">
                {{ editor.id ? '已发布公告需先下架才能编辑' : '可先存为草稿，确认后再发布' }}
              </p>
            </div>
            <button type="button" class="close" @click="closeEditor">×</button>
          </header>

          <p v-if="editor.error" class="alert error">{{ editor.error }}</p>

          <label class="field">
            <span>公告标题 <em>最多 128 字</em></span>
            <input v-model="editor.title" type="text" maxlength="128" placeholder="如：图书馆自习区开放时间调整通知" />
            <small class="counter">{{ editor.title.length }} / 128</small>
          </label>

          <label class="field">
            <span>公告正文 <em>最多 2000 字</em></span>
            <textarea
              v-model="editor.content"
              rows="9"
              maxlength="2000"
              placeholder="填写公告正文，支持换行"
            ></textarea>
            <small class="counter">{{ editor.content.length }} / 2000</small>
          </label>

          <footer class="modal-foot">
            <button type="button" class="ghost" :disabled="editor.saving" @click="closeEditor">取消</button>
            <template v-if="!editor.id">
              <button type="button" class="ghost" :disabled="editor.saving" @click="submit(false)">
                存为草稿
              </button>
              <button type="button" class="primary" :disabled="editor.saving" @click="submit(true)">
                {{ editor.saving ? '提交中…' : '直接发布' }}
              </button>
            </template>
            <button v-else type="button" class="primary" :disabled="editor.saving" @click="submit(false)">
              {{ editor.saving ? '保存中…' : '保存修改' }}
            </button>
          </footer>
        </div>
      </div>

      <!-- 预览 -->
      <div v-if="preview.visible" class="modal-mask" @click.self="closePreview">
        <div class="modal">
          <header class="modal-head">
            <div>
              <h2>{{ preview.data?.title }}</h2>
              <p class="modal-sub">
                <span class="badge" :class="statusClass(preview.data?.status)">{{ preview.data?.statusText }}</span>
                · {{ preview.data?.publisherName || '管理员' }}
                · {{ preview.data?.publishTime ? formatDateTime(preview.data.publishTime) : '尚未发布' }}
              </p>
            </div>
            <button type="button" class="close" @click="closePreview">×</button>
          </header>
          <p class="preview-content">{{ preview.data?.content }}</p>
          <footer class="modal-foot">
            <button type="button" class="ghost" @click="closePreview">关闭</button>
          </footer>
        </div>
      </div>
    </section>
  </AdminLayout>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import AdminLayout from '../../layouts/AdminLayout.vue'
import {
  createAnnouncement,
  getAdminAnnouncements,
  publishAnnouncement,
  updateAnnouncement,
  withdrawAnnouncement
} from '../../api/announcement'

const statusOptions = [
  { value: '', label: '全部' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'WITHDRAWN', label: '已下架' }
]

const items = ref([])
const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const actingId = ref(null)

const filters = reactive({ status: '', keyword: '' })
const editor = reactive({
  visible: false,
  id: null,
  title: '',
  content: '',
  error: '',
  saving: false
})
const preview = reactive({ visible: false, data: null })

function statusClass(status) {
  return {
    DRAFT: 'draft',
    PUBLISHED: 'published',
    WITHDRAWN: 'withdrawn'
  }[status] || ''
}

function formatDateTime(value) {
  return value ? value.replace('T', ' ').slice(0, 16) : ''
}

function setStatus(value) {
  filters.status = value
  loadList()
}

async function loadList() {
  loading.value = true
  errorMessage.value = ''
  try {
    const params = {}
    if (filters.status) params.status = filters.status
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    const body = await getAdminAnnouncements(params)
    items.value = body.data || []
  } catch (error) {
    items.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function openCreate() {
  successMessage.value = ''
  editor.visible = true
  editor.id = null
  editor.title = ''
  editor.content = ''
  editor.error = ''
  editor.saving = false
}

function openEdit(item) {
  successMessage.value = ''
  editor.visible = true
  editor.id = item.id
  editor.title = item.title
  editor.content = item.content
  editor.error = ''
  editor.saving = false
}

function closeEditor() {
  if (editor.saving) return
  editor.visible = false
}

async function submit(publishNow) {
  if (editor.saving) return
  const title = editor.title.trim()
  const content = editor.content.trim()
  if (!title) {
    editor.error = '请填写公告标题'
    return
  }
  if (!content) {
    editor.error = '请填写公告正文'
    return
  }

  editor.saving = true
  editor.error = ''
  try {
    if (editor.id) {
      const body = await updateAnnouncement(editor.id, { title, content })
      successMessage.value = body.message || '公告已更新'
    } else {
      const body = await createAnnouncement({ title, content, publishNow })
      successMessage.value = body.message || '公告已创建'
    }
    editor.visible = false
    await loadList()
  } catch (error) {
    editor.error = error.message
  } finally {
    editor.saving = false
  }
}

async function publish(item) {
  if (actingId.value) return
  if (!window.confirm(`确认发布公告「${item.title}」吗？发布后师生端立即可见。`)) return
  actingId.value = item.id
  errorMessage.value = ''
  successMessage.value = ''
  try {
    const body = await publishAnnouncement(item.id)
    successMessage.value = body.message || '公告已发布'
    await loadList()
  } catch (error) {
    errorMessage.value = error.message
    await loadList()
  } finally {
    actingId.value = null
  }
}

async function withdraw(item) {
  if (actingId.value) return
  if (!window.confirm(`确认下架公告「${item.title}」吗？下架后师生端不再展示，可编辑后重新发布。`)) return
  actingId.value = item.id
  errorMessage.value = ''
  successMessage.value = ''
  try {
    const body = await withdrawAnnouncement(item.id)
    successMessage.value = body.message || '公告已下架'
    await loadList()
  } catch (error) {
    errorMessage.value = error.message
    await loadList()
  } finally {
    actingId.value = null
  }
}

function openPreview(item) {
  preview.visible = true
  preview.data = item
}

function closePreview() {
  preview.visible = false
}

onMounted(loadList)
</script>

<style scoped>
.announcement-admin {
  max-width: 1080px;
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

.status-strip {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-bottom: 16px;
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
}

.status-chip {
  height: 34px;
  padding: 0 14px;
  border: 1px solid var(--color-border);
  border-radius: 17px;
  background: #fff;
  color: var(--color-text);
  font-size: 13px;
}

.status-chip.active {
  border-color: var(--color-primary);
  background: #e8f0fe;
  color: var(--color-primary);
  font-weight: 600;
}

.strip-actions {
  display: flex;
  flex: 1;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 8px;
}

.search input {
  width: 220px;
  height: 34px;
  padding: 0 12px;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  font-size: 13px;
}

.primary,
.ghost,
.danger {
  height: 34px;
  padding: 0 14px;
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
  border: 1px solid #e8b4b4;
  background: #fff;
  color: #c0392b;
}

.tiny {
  height: 30px;
  padding: 0 12px;
  font-size: 12px;
}

.card-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 14px;
}

.announcement-card {
  display: flex;
  flex-direction: column;
  padding: 16px;
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
  transition: border-color 0.15s, box-shadow 0.15s;
}

.announcement-card:hover {
  border-color: #c7d7f5;
  box-shadow: 0 6px 18px rgba(31, 79, 191, 0.07);
}

.card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.title-line {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  min-width: 0;
}

.title-line h3 {
  margin: 0;
  font-size: 16px;
  line-height: 1.5;
  word-break: break-word;
}

.badge {
  flex: none;
  padding: 2px 9px;
  border-radius: 10px;
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
}

.draft {
  background: #fff6e5;
  color: #b7791f;
}

.published {
  background: #e9f7ef;
  color: #1e7e45;
}

.withdrawn {
  background: #eef1f5;
  color: #5c6470;
}

.time {
  flex: none;
  color: var(--color-text-weak);
  font-size: 12px;
  white-space: nowrap;
}

.preview {
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
  flex: 1;
  margin: 0 0 12px;
  color: var(--color-text);
  font-size: 13px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.card-foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--color-border);
}

.meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
  color: var(--color-text-weak);
  font-size: 12px;
}

.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.muted {
  color: var(--color-text-weak);
  font-size: 13px;
}

.empty {
  padding: 56px 0;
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
  max-width: 680px;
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
  margin-bottom: 16px;
}

.modal-head h2 {
  margin: 0 0 4px;
  font-size: 18px;
}

.modal-sub {
  margin: 0;
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
  color: var(--color-text-weak);
  font-size: 12px;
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
  flex: none;
}

.field {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 16px;
  font-size: 12px;
  color: var(--color-text-weak);
}

.field > span {
  display: flex;
  align-items: center;
  gap: 8px;
}

.field em {
  font-style: normal;
  color: #9aa3af;
}

.field input,
.field textarea {
  width: 100%;
  border: 1px solid var(--color-border);
  border-radius: 8px;
  background: #fff;
  color: var(--color-text);
  font-size: 14px;
}

.field input {
  height: 40px;
  padding: 0 12px;
}

.field textarea {
  padding: 10px 12px;
  line-height: 1.7;
  resize: vertical;
}

.counter {
  align-self: flex-end;
  color: var(--color-text-weak);
  font-size: 12px;
}

.preview-content {
  margin: 0;
  color: var(--color-text);
  font-size: 14px;
  line-height: 1.9;
  white-space: pre-wrap;
  word-break: break-word;
}

.modal-foot {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 4px;
  padding-top: 16px;
  border-top: 1px solid var(--color-border);
}

.modal-foot button {
  height: 38px;
  padding: 0 18px;
}

@media (max-width: 760px) {
  .status-strip {
    flex-direction: row;
    flex-wrap: wrap;
  }

  .status-chip {
    flex: 1;
  }

  .strip-actions {
    width: 100%;
    justify-content: stretch;
  }

  .strip-actions .search {
    flex: 1;
    min-width: 0;
  }

  .strip-actions .search input {
    width: 100%;
  }

  .strip-actions button {
    flex: 1;
  }

  .card-list {
    grid-template-columns: 1fr;
  }

  .card-head {
    flex-direction: column;
    gap: 4px;
  }

  .card-foot {
    align-items: stretch;
  }

  .actions {
    justify-content: flex-end;
  }

  .modal-foot button {
    flex: 1;
  }
}
</style>
