import request from './request'

/** 开放楼栋列表 */
export function getBuildings() {
  return request.get('/spaces/buildings')
}

/** 楼栋详情 */
export function getBuilding(id) {
  return request.get(`/spaces/buildings/${id}`)
}

/** 房间列表，params: { buildingId, status, roomType } */
export function getRooms(params) {
  return request.get('/spaces/rooms', { params })
}

/** 座位面板，params: { roomId, date, startTime, endTime } */
export function getSeatPanel(params) {
  return request.get('/spaces/seats', { params })
}

/** 当前预约规则 */
export function getSeatRules() {
  return request.get('/seat-reservations/rules')
}

/** 提交预约，payload: { seatId, reserveDate, startTime, endTime } */
export function createSeatReservation(payload) {
  return request.post('/seat-reservations', payload)
}

/** 我的预约，params: { date, status } */
export function getMyReservations(params) {
  return request.get('/seat-reservations', { params })
}

/** 我的预约详情 */
export function getMyReservation(id) {
  return request.get(`/seat-reservations/${id}`)
}

/** 取消本人的预约 */
export function cancelSeatReservation(id) {
  return request.post(`/seat-reservations/${id}/cancel`)
}

/** 到场签到 */
export function checkInSeatReservation(id) {
  return request.post(`/seat-reservations/${id}/check-in`)
}

/** 暂时离开，座位与个人时段占用继续保留 */
export function leaveSeatReservation(id) {
  return request.post(`/seat-reservations/${id}/leave`)
}

/** 暂离后返回座位 */
export function returnSeatReservation(id) {
  return request.post(`/seat-reservations/${id}/return`)
}

/** 提前结束预约 */
export function finishSeatReservation(id) {
  return request.post(`/seat-reservations/${id}/finish`)
}
