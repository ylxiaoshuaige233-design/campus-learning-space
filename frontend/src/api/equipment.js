import request from './request'

/** 设备目录 / 台账，params: { category, status, keyword } */
export function getEquipments(params) {
  return request.get('/equipments', { params })
}

/** 管理员新增设备，payload: { name, category, totalQty, pickupLocation } */
export function createEquipment(payload) {
  return request.post('/equipments', payload)
}

/** 管理员编辑设备，payload: { name, category, pickupLocation, status } */
export function updateEquipment(id, payload) {
  return request.put(`/equipments/${id}`, payload)
}

/** 管理员库存调整，payload: { delta } */
export function adjustEquipmentStock(id, payload) {
  return request.post(`/equipments/${id}/stock-adjust`, payload)
}

/** 学生 / 教师提交借用申请，payload: { quantity } */
export function applyEquipmentBorrow(equipmentId, payload) {
  return request.post(`/equipments/${equipmentId}/borrow`, payload)
}

/** 我的借用记录，params: { status } */
export function getMyEquipmentBorrows(params) {
  return request.get('/equipment-borrows/my', { params })
}

/** 管理端借用记录，params: { status, keyword, overdueOnly } */
export function getEquipmentBorrows(params) {
  return request.get('/equipment-borrows', { params })
}

/** 借用记录详情 */
export function getEquipmentBorrowDetail(id) {
  return request.get(`/equipment-borrows/${id}`)
}

/** 申请人取消 */
export function cancelEquipmentBorrow(id) {
  return request.post(`/equipment-borrows/${id}/cancel`)
}

/** 管理员审核，payload: { approved, remark } */
export function reviewEquipmentBorrow(id, payload) {
  return request.post(`/equipment-borrows/${id}/review`, payload)
}

/** 管理员领取登记 */
export function pickupEquipmentBorrow(id) {
  return request.post(`/equipment-borrows/${id}/pickup`)
}

/** 管理员归还验收，payload: { remark } */
export function returnEquipmentBorrow(id, payload) {
  return request.post(`/equipment-borrows/${id}/return`, payload)
}
