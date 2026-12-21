import request from './request'

/** 本人通知列表，params: { category, readFlag } */
export function getNotifications(params) {
  return request.get('/notifications', { params })
}

/** 未读数与总数 */
export function getNotificationSummary() {
  return request.get('/notifications/unread-count')
}

/** 通知详情 */
export function getNotification(id) {
  return request.get(`/notifications/${id}`)
}

/** 标记单条已读 */
export function markNotificationRead(id) {
  return request.post(`/notifications/${id}/read`)
}

/** 全部已读 */
export function markAllNotificationsRead() {
  return request.post('/notifications/read-all')
}
