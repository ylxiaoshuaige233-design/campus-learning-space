import request from './request'

/** 教师发布活动 */
export function publishActivity(payload) {
  return request.post('/activities', payload)
}

/** 教师本人活动列表，params: { status } */
export function getMyActivities(params) {
  return request.get('/activities/mine', { params })
}

/** 教师活动管理详情 */
export function getActivityManage(id) {
  return request.get(`/activities/${id}/manage`)
}

/** 教师取消活动 */
export function cancelActivity(id) {
  return request.post(`/activities/${id}/cancel`)
}

/** 教师审核报名，payload: { approved, remark } */
export function reviewActivityEnrollment(id, enrollmentId, payload) {
  return request.post(`/activities/${id}/enrollments/${enrollmentId}/review`, payload)
}

/** 教师创建签到任务，payload: { openTime, closeTime } */
export function createActivitySignTask(id, payload) {
  return request.post(`/activities/${id}/sign-task`, payload)
}

/** 学生可报名活动列表，params: { activityType, keyword } */
export function getActivityList(params) {
  return request.get('/activities', { params })
}

/** 学生我的报名 */
export function getMyEnrollments() {
  return request.get('/activities/my')
}

/** 学生活动详情 */
export function getActivityDetail(id) {
  return request.get(`/activities/${id}`)
}

/** 学生报名 */
export function enrollActivity(id) {
  return request.post(`/activities/${id}/enroll`)
}

/** 学生取消报名 */
export function cancelActivityEnrollment(id) {
  return request.post(`/activities/${id}/cancel-enrollment`)
}

/** 学生签到 */
export function signActivity(id) {
  return request.post(`/activities/${id}/sign`)
}

/** 学生提交反馈，payload: { content } */
export function submitActivityFeedback(id, payload) {
  return request.post(`/activities/${id}/feedback`, payload)
}
