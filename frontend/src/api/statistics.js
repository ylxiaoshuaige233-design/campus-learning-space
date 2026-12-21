import request from './request'

/** 统计概览，params: { startDate, endDate } */
export function getStatisticsOverview(params) {
  return request.get('/admin/statistics/overview', { params })
}

/** 近 7 天趋势 */
export function getStatisticsTrends() {
  return request.get('/admin/statistics/trends')
}
