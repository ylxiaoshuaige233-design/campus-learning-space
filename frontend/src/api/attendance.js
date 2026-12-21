import request from './request'

/** 教师为课次创建签到任务 */
export function createTask(courseSessionId) {
  return request.post('/class-attendance/tasks', { courseSessionId })
}

/** 教师任务详情：任务、统计、名单、请假与补签申请 */
export function getTaskDetail(taskId) {
  return request.get(`/class-attendance/tasks/${taskId}`)
}

/** 获取或刷新当前动态二维码令牌 */
export function getTaskToken(taskId) {
  return request.get(`/class-attendance/tasks/${taskId}/token`)
}

/** 教师手动结束签到 */
export function closeTask(taskId) {
  return request.post(`/class-attendance/tasks/${taskId}/close`)
}

/** 审核请假 */
export function reviewLeave(id, approved, remark = '') {
  return request.post(`/class-attendance/leaves/${id}/review`, { approved, remark })
}

/** 审核补签 */
export function reviewMakeup(id, approved, remark = '') {
  return request.post(`/class-attendance/makeups/${id}/review`, { approved, remark })
}

/** 学生本人课程、待签到任务、记录与申请 */
export function getMyAttendance() {
  return request.get('/class-attendance/my')
}

/** 学生登录后校验二维码并获取任务摘要 */
export function getSignInfo(taskId, token) {
  return request.get('/class-attendance/sign-info', { params: { taskId, token } })
}

/** 学生提交签到 */
export function sign(taskId, token) {
  return request.post('/class-attendance/sign', { taskId, token })
}

/** 学生提交请假申请 */
export function applyLeave(taskId, reason) {
  return request.post('/class-attendance/leave', { taskId, reason })
}

/** 学生提交补签申请 */
export function applyMakeup(taskId, reason) {
  return request.post('/class-attendance/makeup', { taskId, reason })
}
