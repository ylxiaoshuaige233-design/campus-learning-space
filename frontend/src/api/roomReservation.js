import request from './request'

/** 教师查询开放房间；给出日期与时段时只返回该时段无占用的房间 */
export function getAvailableRooms(params) {
  return request.get('/room-reservations/available-rooms', { params })
}

/** 教师提交教室预约申请 */
export function createRoomReservation(payload) {
  return request.post('/room-reservations', payload)
}

/** 教师本人预约记录，params: { status, date } */
export function getMyRoomReservations(params) {
  return request.get('/room-reservations/my', { params })
}

/** 教师取消本人预约 */
export function cancelRoomReservation(id) {
  return request.post(`/room-reservations/${id}/cancel`)
}

/** 管理员预约列表，params: { status, date, roomId } */
export function getAdminRoomReservations(params) {
  return request.get('/admin/room-reservations', { params })
}

/** 管理员预约详情 */
export function getAdminRoomReservation(id) {
  return request.get(`/admin/room-reservations/${id}`)
}

/** 管理员审核，payload: { approved, rejectReason } */
export function reviewRoomReservation(id, payload) {
  return request.post(`/admin/room-reservations/${id}/review`, payload)
}

/** 管理员查看指定日期的房间占用，params: { date, buildingId, roomId } */
export function getRoomOccupancy(params) {
  return request.get('/admin/room-reservations/occupancy', { params })
}
