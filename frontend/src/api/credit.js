import request from './request'

/** 本人信用概览 */
export function getCreditSummary() {
  return request.get('/credits/my/summary')
}

/** 本人信用事件，params: { eventType } */
export function getMyCreditEvents(params) {
  return request.get('/credits/my/events', { params })
}

/** 信用事件详情 */
export function getCreditEventDetail(id) {
  return request.get(`/credits/events/${id}`)
}

/** 提交信用申诉，payload: { reason } */
export function submitCreditAppeal(id, payload) {
  return request.post(`/credits/events/${id}/appeal`, payload)
}

/** 管理端信用事件，params: { keyword, eventType, actionStatus, appealStatus, startDate, endDate } */
export function getAdminCreditEvents(params) {
  return request.get('/admin/credits/events', { params })
}

/** 管理员信用处置，payload: { restrictUntil, remark } */
export function createCreditAction(id, payload) {
  return request.post(`/admin/credits/events/${id}/action`, payload)
}

/** 管理端申诉列表，params: { status, keyword } */
export function getAdminCreditAppeals(params) {
  return request.get('/admin/credits/appeals', { params })
}

/** 管理员审核申诉，payload: { approved, remark } */
export function reviewCreditAppeal(id, payload) {
  return request.post(`/admin/credits/appeals/${id}/review`, payload)
}
