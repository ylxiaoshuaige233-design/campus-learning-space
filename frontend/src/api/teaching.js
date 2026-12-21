import request from './request'

/** 教师本人课程与教学班 */
export function getTeacherCourses() {
  return request.get('/teaching/courses')
}

/** 教学班学生名单 */
export function getClassStudents(classId) {
  return request.get(`/teaching/classes/${classId}/students`)
}

/** 教学班课次与签到任务摘要 */
export function getClassSessions(classId) {
  return request.get(`/teaching/classes/${classId}/sessions`)
}

/** 新建课次，payload: { courseClassId, roomId, sessionDate, startTime, endTime } */
export function createSession(payload) {
  return request.post('/teaching/sessions', payload)
}

/** 可用的教室资源 */
export function getClassrooms() {
  return request.get('/spaces/rooms', { params: { roomType: 'CLASSROOM', status: 'OPEN' } })
}
