<template>
  <AdminLayout>
    <section class="equipment-admin">
      <header class="page-head">
        <div>
          <h1>设备台账</h1>
          <p class="subtitle">维护设备基础信息与库存，暂停后不可新申请但已借出记录不受影响</p>
        </div>
        <router-link class="link" to="/admin">返回管理员端 →</router-link>
      </header>

      <p v-if="errorMessage" class="alert error">{{ errorMessage }}</p>
      <p v-if="successMessage" class="alert success">{{ successMessage }}</p>

      <div class="filters">
        <label class="field">
          <span>分类</span>
          <select v-model="filters.category" @change="loadList">
            <option value="">全部分类</option>
            <option v-for="item in categoryOptions" :key="item" :value="item">{{ item }}</option>
          </select>
        </label>
        <label class="field">
          <span>状态</span>
          <select v-model="filters.status" @change="loadList">
            <option value="">全部状态</option>
            <option value="OPEN">开放</option>
            <option value="PAUSED">已暂停</option>
          </select>
        </label>
        <label class="field grow">
          <span>关键词</span>
          <input
            v-model="filters.keyword"
            type="text"
            placeholder="搜索名称、分类或领取地点"
            @keyup.enter="loadList"
          />
        </label>
        <button type="button" class="ghost" @click="resetFilters">重置</button>
        <button type="button" class="primary" @click="openCreate">新增设备</button>
      </div>

      <p v-if="loading" class="muted">正在加载设备台账…</p>
      <div v-else-if="items.length" class="table-wrap">
        <table class="table">
          <thead>
            <tr>
              <th>设备</th>
              <th>分类</th>
              <th>库存（可用 / 锁定 / 借出 / 维修 / 总数）</th>
              <th>领取地点</th>
              <th>状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in items" :key="item.id">
              <td data-label="设备"><strong>{{ item.name }}</strong></td>
              <td data-label="分类">{{ item.category }}</td>
              <td data-label="库存">
                <span class="qty">
                  {{ item.availableQty }} / {{ item.lockedQty }} / {{ item.borrowedQty }} /
                  {{ item.repairingQty }} / {{ item.totalQty }}
                </span>
              </td>
              <td data-label="领取地点">{{ item.pickupLocation }}</td>
              <td data-label="状态">
                <span class="status" :class="item.status.toLowerCase()">{{ item.statusText }}</span>
              </td>
              <td data-label="操作">
                <div class="row-actions">
                  <button type="button" class="ghost tiny" @click="openEdit(item)">编辑</button>
                  <button type="button" class="ghost tiny" @click="openAdjust(item)">调整库存</button>
                  <button type="button" class="ghost tiny" @click="toggleStatus(item)">
                    {{ item.status === 'OPEN' ? '暂停' : '恢复' }}
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-else class="muted empty">没有符合条件的设备</p>
    </section>

    <div v-if="form.visible" class="modal-mask" @click.self="closeForm">
      <div class="modal">
        <header class="modal-head">
          <h2>{{ form.mode === 'create' ? '新增设备' : '编辑设备' }}</h2>
          <button type="button" class="close" @click="closeForm">×</button>
        </header>
        <p v-if="form.error" class="alert error">{{ form.error }}</p>

        <div class="form-grid">
          <label class="field">
            <span>设备名称</span>
            <input v-model="form.name" type="text" maxlength="64" placeholder="如 USB 充电台灯" />
          </label>
          <label class="field">
            <span>分类</span>
            <input v-model="form.category" type="text" maxlength="32" placeholder="如 台灯" />
          </label>
          <label v-if="form.mode === 'create'" class="field">
            <span>设备总数</span>
            <input v-model.number="form.totalQty" type="number" min="1" />
          </label>
          <label v-if="form.mode === 'edit'" class="field">
            <span>状态</span>
            <select v-model="form.status">
              <option value="OPEN">开放</option>
              <option value="PAUSED">已暂停</option>
            </select>
          </label>
          <label class="field">
            <span>领取地点</span>
            <input v-model="form.pickupLocation" type="text" maxlength="128" placeholder="如 教A楼 101 前台" />
          </label>
        </div>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="form.acting" @click="closeForm">取消</button>
          <button type="button" class="primary" :disabled="form.acting" @click="submitForm">
            {{ form.acting ? '保存中…' : '保存' }}
          </button>
        </footer>
      </div>
    </div>

    <div v-if="adjust.visible" class="modal-mask" @click.self="closeAdjust">
      <div class="modal narrow">
        <header class="modal-head">
          <div>
            <h2>调整库存</h2>
            <p class="modal-sub">{{ adjust.data?.name }}</p>
          </div>
          <button type="button" class="close" @click="closeAdjust">×</button>
        </header>
        <p v-if="adjust.error" class="alert error">{{ adjust.error }}</p>

        <div class="adjust-info">
          <span>当前总数</span><strong>{{ adjust.data?.totalQty }}</strong>
          <span>可用</span><strong>{{ adjust.data?.availableQty }}</strong>
          <span>锁定</span><strong>{{ adjust.data?.lockedQty }}</strong>
          <span>借出</span><strong>{{ adjust.data?.borrowedQty }}</strong>
        </div>

        <label class="field">
          <span>调整数量（正数增加，负数减少）</span>
          <input v-model.number="adjust.delta" type="number" placeholder="例如 5 或 -3" />
        </label>
        <p class="hint">减少时只能扣减可用库存，总数不能小于 1，四类库存之和始终等于总数。</p>

        <footer class="modal-foot">
          <button type="button" class="ghost" :disabled="adjust.acting" @click="closeAdjust">取消</button>
          <button type="button" class="primary" :disabled="adjust.acting" @click="submitAdjust">
            {{ adjust.acting ? '提交中…' : '确认调整' }}
          </button>
        </footer>
      </div>
    </div>
  </AdminLayout>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import AdminLayout from '../../layouts/AdminLayout.vue'
import {
  adjustEquipmentStock,
  createEquipment,
  getEquipments,
  updateEquipment
} from '../../api/equipment'

const items = ref([])
const categoryOptions = ref([])
const loading = ref(false)
const errorMessage = ref('')
const successMessage = ref('')
const filters = reactive({ category: '', status: '', keyword: '' })

const form = reactive({
  visible: false,
  mode: 'create',
  id: null,
  name: '',
  category: '',
  totalQty: 1,
  pickupLocation: '教A楼 101 前台',
  status: 'OPEN',
  error: '',
  acting: false
})

const adjust = reactive({
  visible: false,
  data: null,
  delta: null,
  error: '',
  acting: false
})

async function loadCategoryOptions() {
  try {
    const body = await getEquipments({})
    const merged = new Set(categoryOptions.value)
    ;(body.data || []).forEach((item) => merged.add(item.category))
    categoryOptions.value = [...merged].sort()
  } catch (error) {
    // 分类选项失败不阻塞列表
  }
}

async function loadList() {
  errorMessage.value = ''
  loading.value = true
  try {
    const params = {}
    if (filters.category) params.category = filters.category
    if (filters.status) params.status = filters.status
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    const body = await getEquipments(params)
    items.value = body.data || []
    const merged = new Set(categoryOptions.value)
    items.value.forEach((item) => merged.add(item.category))
    categoryOptions.value = [...merged].sort()
  } catch (error) {
    items.value = []
    errorMessage.value = error.message
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  filters.category = ''
  filters.status = ''
  filters.keyword = ''
  loadList()
}

function openCreate() {
  form.visible = true
  form.mode = 'create'
  form.id = null
  form.name = ''
  form.category = ''
  form.totalQty = 1
  form.pickupLocation = '教A楼 101 前台'
  form.status = 'OPEN'
  form.error = ''
}

function openEdit(item) {
  form.visible = true
  form.mode = 'edit'
  form.id = item.id
  form.name = item.name
  form.category = item.category
  form.totalQty = item.totalQty
  form.pickupLocation = item.pickupLocation
  form.status = item.status
  form.error = ''
}

function closeForm() {
  if (form.acting) return
  form.visible = false
}

async function submitForm() {
  if (form.acting) return
  form.error = ''
  if (!form.name.trim() || !form.category.trim() || !form.pickupLocation.trim()) {
    form.error = '设备名称、分类和领取地点不能为空'
    return
  }
  if (form.mode === 'create' && (!Number.isInteger(Number(form.totalQty)) || Number(form.totalQty) < 1)) {
    form.error = '设备总数至少为 1'
    return
  }
  form.acting = true
  try {
    const body =
      form.mode === 'create'
        ? await createEquipment({
            name: form.name.trim(),
            category: form.category.trim(),
            totalQty: Number(form.totalQty),
            pickupLocation: form.pickupLocation.trim()
          })
        : await updateEquipment(form.id, {
            name: form.name.trim(),
            category: form.category.trim(),
            pickupLocation: form.pickupLocation.trim(),
            status: form.status
          })
    successMessage.value = body.message || '保存成功'
    form.visible = false
    await Promise.all([loadList(), loadCategoryOptions()])
  } catch (error) {
    form.error = error.message
  } finally {
    form.acting = false
  }
}

async function toggleStatus(item) {
  const next = item.status === 'OPEN' ? 'PAUSED' : 'OPEN'
  const label = next === 'PAUSED' ? '暂停' : '恢复'
  if (!window.confirm(`确认${label}设备「${item.name}」吗？`)) return
  errorMessage.value = ''
  try {
    const body = await updateEquipment(item.id, {
      name: item.name,
      category: item.category,
      pickupLocation: item.pickupLocation,
      status: next
    })
    successMessage.value = body.message || '操作成功'
    await loadList()
  } catch (error) {
    errorMessage.value = error.message
  }
}

function openAdjust(item) {
  adjust.visible = true
  adjust.data = item
  adjust.delta = null
  adjust.error = ''
}

function closeAdjust() {
  if (adjust.acting) return
  adjust.visible = false
}

async function submitAdjust() {
  if (adjust.acting) return
  adjust.error = ''
  const delta = Number(adjust.delta)
  if (!Number.isInteger(delta) || delta === 0) {
    adjust.error = '请输入非 0 的整数调整数量'
    return
  }
  adjust.acting = true
  try {
    const body = await adjustEquipmentStock(adjust.data.id, { delta })
    successMessage.value = body.message || '库存已调整'
    adjust.visible = false
    await loadList()
  } catch (error) {
    adjust.error = error.message
  } finally {
    adjust.acting = false
  }
}

onMounted(() => {
  loadList()
  loadCategoryOptions()
})
</script>

<style scoped>
.equipment-admin {
  max-width: 1200px;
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

.tiny {
  height: 30px;
  padding: 0 10px;
  font-size: 12px;
}

.table-wrap {
  border: 1px solid var(--color-border);
  border-radius: 10px;
  background: #fff;
  overflow: hidden;
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.table th,
.table td {
  padding: 12px 14px;
  text-align: left;
  border-bottom: 1px solid #eef1f5;
  vertical-align: middle;
}

.table th {
  background: #f8fafc;
  color: var(--color-text-weak);
  font-weight: 500;
  white-space: nowrap;
}

.table tbody tr:last-child td {
  border-bottom: none;
}

.qty {
  color: var(--color-text-weak);
  white-space: nowrap;
}

.row-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.status {
  padding: 2px 10px;
  border-radius: 10px;
  font-size: 12px;
  background: #eef1f5;
  color: #5c6470;
  white-space: nowrap;
}

.status.open {
  background: #e9f7ef;
  color: #1e7e45;
}

.status.paused {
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
  max-width: 560px;
  max-height: 90vh;
  overflow-y: auto;
  padding: 20px;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.25);
}

.modal.narrow {
  max-width: 440px;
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
  gap: 12px;
}

.adjust-info {
  display: grid;
  grid-template-columns: 72px 1fr;
  gap: 8px 12px;
  margin-bottom: 14px;
  padding: 12px;
  border-radius: 10px;
  background: #f8fafc;
  font-size: 13px;
}

.adjust-info span {
  color: var(--color-text-weak);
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

@media (max-width: 760px) {
  .filters {
    flex-direction: column;
    align-items: stretch;
  }

  .filters .field input,
  .filters .field select,
  .filters button {
    width: 100%;
  }

  .table-wrap {
    border: none;
    background: transparent;
  }

  .table,
  .table thead,
  .table tbody,
  .table tr,
  .table td {
    display: block;
    width: 100%;
  }

  .table thead {
    display: none;
  }

  .table tr {
    margin-bottom: 12px;
    border: 1px solid var(--color-border);
    border-radius: 10px;
    background: #fff;
    overflow: hidden;
  }

  .table td {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;
    padding: 10px 14px;
    text-align: right;
  }

  .table td::before {
    content: attr(data-label);
    flex: none;
    color: var(--color-text-weak);
    font-size: 12px;
  }

  .table td:last-child {
    padding-bottom: 12px;
  }

  .row-actions {
    justify-content: flex-end;
  }

  .modal-foot button {
    flex: 1;
  }
}
</style>
