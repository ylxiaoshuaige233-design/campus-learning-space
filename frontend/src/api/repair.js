import request from './request'

/** 提交报修，payload: { targetType, targetId, quantity, description } */
export function createRepair(payload) {
  return request.post('/repairs', payload)
}

/** 本人报修列表，params: { status, targetType } */
export function getMyRepairs(params) {
  return request.get('/repairs/my', { params })
}

/** 报修详情 */
export function getRepairDetail(id) {
  return request.get(`/repairs/${id}`)
}

/** 管理端报修列表，params: { status, targetType, keyword, startDate, endDate } */
export function getAdminRepairs(params) {
  return request.get('/admin/repairs', { params })
}

/** 管理端状态统计，params 同列表（不含 status） */
export function getAdminRepairStats(params) {
  return request.get('/admin/repairs/stats', { params })
}

/** 管理员受理工单，payload: { remark } */
export function acceptRepair(id, payload) {
  return request.post(`/admin/repairs/${id}/accept`, payload)
}

/** 管理员追加处理说明，payload: { remark } */
export function addRepairNote(id, payload) {
  return request.post(`/admin/repairs/${id}/notes`, payload)
}

/** 管理员完成维修，payload: { remark } */
export function completeRepair(id, payload) {
  return request.post(`/admin/repairs/${id}/complete`, payload)
}

/** 管理员关闭工单，payload: { remark } */
export function closeRepair(id, payload) {
  return request.post(`/admin/repairs/${id}/close`, payload)
}
