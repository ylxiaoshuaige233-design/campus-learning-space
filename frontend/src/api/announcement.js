import request from './request'

/** 已发布公告列表 */
export function getAnnouncements(params) {
  return request.get('/announcements', { params })
}

/** 公告详情 */
export function getAnnouncement(id) {
  return request.get(`/announcements/${id}`)
}

/** 管理端公告列表 */
export function getAdminAnnouncements(params) {
  return request.get('/admin/announcements', { params })
}

/** 新建公告 */
export function createAnnouncement(payload) {
  return request.post('/admin/announcements', payload)
}

/** 编辑公告 */
export function updateAnnouncement(id, payload) {
  return request.put(`/admin/announcements/${id}`, payload)
}

/** 发布 / 重新发布 */
export function publishAnnouncement(id) {
  return request.post(`/admin/announcements/${id}/publish`)
}

/** 下架 */
export function withdrawAnnouncement(id) {
  return request.post(`/admin/announcements/${id}/withdraw`)
}
