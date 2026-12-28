import request from '@/api/request'

export function getAdminUsers(params) {
  return request.get('/admin/users', { params })
}

export function updateUserStatus(id, status) {
  return request.put(`/admin/users/${id}/status`, null, { params: { status } })
}

export function getAdminOrders(params) {
  return request.get('/admin/orders', { params })
}

export function getAdminRefunds(params) {
  return request.get('/admin/refunds', { params })
}

export function auditRefund(id, approve) {
  return request.put(`/admin/refunds/${id}/audit`, { approve })
}

// ---------------- 优惠券活动（M5） ----------------

export function getAdminCoupons(params) {
  return request.get('/admin/coupons', { params })
}

export function createAdminCoupon(data) {
  return request.post('/admin/coupons', data)
}

export function updateAdminCoupon(id, data) {
  return request.put(`/admin/coupons/${id}`, data)
}

export function updateAdminCouponStatus(id, status) {
  return request.post(`/admin/coupons/${id}/status`, { status })
}

export function deleteAdminCoupon(id) {
  return request.delete(`/admin/coupons/${id}`)
}

export function getAdminCouponStats(id) {
  return request.get(`/admin/coupons/${id}/stats`)
}

// ---------------- 排片管理（M6） ----------------

export function getAdminSchedules(params) {
  return request.get('/admin/schedules', { params })
}

export function getScheduleOptions() {
  return request.get('/admin/schedules/options')
}

export function getScheduleImpact(id) {
  return request.get(`/admin/schedules/${id}/impact`)
}

export function createSchedule(data) {
  return request.post('/admin/schedules', data)
}

export function updateSchedule(id, data) {
  return request.put(`/admin/schedules/${id}`, data)
}

export function patchScheduleStatus(id, data) {
  return request.patch(`/admin/schedules/${id}/status`, data)
}

export function deleteSchedule(id) {
  return request.delete(`/admin/schedules/${id}`)
}

// ---------------- 电影管理（A1） ----------------

export function getAdminMovies(params) {
  return request.get('/admin/movies', { params })
}

export function getAdminMovieOptions() {
  return request.get('/admin/movies/options')
}

export function getAdminMovieDetail(id) {
  return request.get(`/admin/movies/${id}`)
}

export function createAdminMovie(data) {
  return request.post('/admin/movies', data)
}

export function updateAdminMovie(id, data) {
  return request.put(`/admin/movies/${id}`, data)
}

export function patchAdminMovieStatus(id, status) {
  return request.patch(`/admin/movies/${id}/status`, null, { params: { status } })
}

export function patchAdminMovieHot(id, hot) {
  return request.patch(`/admin/movies/${id}/hot`, null, { params: { hot } })
}

export function deleteAdminMovie(id) {
  return request.delete(`/admin/movies/${id}`)
}

export function uploadMoviePoster(file) {
  const form = new FormData()
  form.append('file', file)
  return request.post('/admin/movies/upload', form, { headers: { 'Content-Type': 'multipart/form-data' } })
}

export function getAdminMovieCategories() {
  return request.get('/admin/movies/categories')
}

export function createAdminMovieCategory(data) {
  return request.post('/admin/movies/categories', data)
}

export function updateAdminMovieCategory(id, data) {
  return request.put(`/admin/movies/categories/${id}`, data)
}

export function deleteAdminMovieCategory(id) {
  return request.delete(`/admin/movies/categories/${id}`)
}

// ---------------- 影院影厅（A2） ----------------

export function getAdminCinemas(params) {
  return request.get('/admin/cinemas', { params })
}

export function getAdminCinemaOptions() {
  return request.get('/admin/cinemas/options')
}

export function getAdminCinemaDetail(id) {
  return request.get(`/admin/cinemas/${id}`)
}

export function createAdminCinema(data) {
  return request.post('/admin/cinemas', data)
}

export function updateAdminCinema(id, data) {
  return request.put(`/admin/cinemas/${id}`, data)
}

export function patchAdminCinemaStatus(id, status) {
  return request.patch(`/admin/cinemas/${id}/status`, null, { params: { status } })
}

export function deleteAdminCinema(id) {
  return request.delete(`/admin/cinemas/${id}`)
}

export function getAdminHalls(params) {
  return request.get('/admin/cinemas/halls', { params })
}

export function getAdminHallDetail(id) {
  return request.get(`/admin/cinemas/halls/${id}`)
}

export function createAdminHall(data) {
  return request.post('/admin/cinemas/halls', data)
}

export function updateAdminHall(id, data) {
  return request.put(`/admin/cinemas/halls/${id}`, data)
}

export function patchAdminHallStatus(id, status) {
  return request.patch(`/admin/cinemas/halls/${id}/status`, null, { params: { status } })
}

export function deleteAdminHall(id) {
  return request.delete(`/admin/cinemas/halls/${id}`)
}

// ---------------- 座位管理（A3） ----------------

export function getAdminSeatOptions() {
  return request.get('/admin/seats/options')
}

export function getAdminSeatHalls(params) {
  return request.get('/admin/seats/halls', { params })
}

export function getAdminSeatSummary(hallId) {
  return request.get(`/admin/seats/halls/${hallId}/summary`)
}

export function getAdminSeatMatrix(hallId) {
  return request.get(`/admin/seats/halls/${hallId}/matrix`)
}

export function getAdminSeatSyncPreview(hallId, seatIds) {
  return request.get(`/admin/seats/halls/${hallId}/sync-preview`, { params: { seatIds } })
}

export function generateAdminSeatMatrix(hallId) {
  return request.post(`/admin/seats/halls/${hallId}/matrix/generate`)
}

export function resetAdminSeatMatrix(hallId) {
  return request.post(`/admin/seats/halls/${hallId}/matrix/reset`)
}

export function patchAdminSeatStatus(seatId, data) {
  return request.patch(`/admin/seats/seats/${seatId}/status`, data)
}

export function patchAdminSeatsStatusBatch(data) {
  return request.patch('/admin/seats/seats/status', data)
}

export function patchAdminSeatType(seatId, seatType) {
  return request.patch(`/admin/seats/seats/${seatId}/type`, null, { params: { seatType } })
}

export function patchAdminSeatsTypeBatch(data) {
  return request.patch('/admin/seats/seats/type', data)
}

// ---------------- 会员与积分（B1） ----------------

export function getAdminMemberOverview() {
  return request.get('/admin/members/overview')
}

export function getAdminMemberLevels() {
  return request.get('/admin/members/levels')
}

export function createAdminMemberLevel(data) {
  return request.post('/admin/members/levels', data)
}

export function updateAdminMemberLevel(id, data) {
  return request.put(`/admin/members/levels/${id}`, data)
}

export function patchAdminMemberLevelStatus(id, status) {
  return request.patch(`/admin/members/levels/${id}/status`, null, { params: { status } })
}

export function getAdminMemberUsers(params) {
  return request.get('/admin/members/users', { params })
}

export function getAdminMemberDetail(userId) {
  return request.get(`/admin/members/users/${userId}`)
}

export function patchAdminMemberLevel(userId, levelId) {
  return request.patch(`/admin/members/users/${userId}/level`, null, { params: { levelId } })
}

export function adjustAdminMemberPoints(data) {
  return request.post('/admin/members/points/adjust', data)
}

export function getAdminPointRecords(params) {
  return request.get('/admin/members/point-records', { params })
}

// ---------------- 消息通知（B2） ----------------

export function getAdminMessageStats() {
  return request.get('/admin/messages/stats')
}

export function getAdminMessages(params) {
  return request.get('/admin/messages', { params })
}

export function sendAdminMessage(data) {
  return request.post('/admin/messages', data)
}

export function deleteAdminMessage(id) {
  return request.delete(`/admin/messages/${id}`)
}

// ---------------- 评价审核（B3） ----------------

export function getAdminReviewStats() {
  return request.get('/admin/reviews/stats')
}

export function getAdminReviews(params) {
  return request.get('/admin/reviews', { params })
}

export function auditAdminReview(id, approve) {
  return request.patch(`/admin/reviews/${id}/audit`, null, { params: { approve } })
}

export function deleteAdminReview(id) {
  return request.delete(`/admin/reviews/${id}`)
}

// ---------------- 改签记录 ----------------

export function getAdminChangeStats() {
  return request.get('/admin/changes/stats')
}

export function getAdminChanges(params) {
  return request.get('/admin/changes', { params })
}

export function settleAdminChange(id, approve = true) {
  return request.patch(`/admin/changes/${id}/settle`, null, { params: { approve } })
}

// ---------------- 操作日志 ----------------

export function getAdminLogStats() {
  return request.get('/admin/logs/stats')
}

export function getAdminLogModules() {
  return request.get('/admin/logs/modules')
}

export function getAdminLogs(params) {
  return request.get('/admin/logs', { params })
}

export function getAdminLogDetail(id) {
  return request.get(`/admin/logs/${id}`)
}

// ---------------- 统计与导出 ----------------

export function getAdminStatistics(params) {
  return request.get('/admin/statistics', { params })
}

export function exportAdminStatistics(params) {
  return request.get('/admin/statistics/export', { params, responseType: 'blob' })
}

// ---------------- 权限与配置 ----------------

export function getAdminRoles() {
  return request.get('/admin/settings/roles')
}

export function getAdminPermissions(roleId) {
  return request.get('/admin/settings/permissions', { params: { roleId } })
}

export function setAdminRolePermissions(roleId, permissionIds) {
  return request.put(`/admin/settings/roles/${roleId}/permissions`, { permissionIds })
}

export function patchAdminRoleStatus(roleId, status) {
  return request.patch(`/admin/settings/roles/${roleId}/status`, null, { params: { status } })
}

export function getAdminConfigs() {
  return request.get('/admin/settings/configs')
}

export function createAdminConfig(data) {
  return request.post('/admin/settings/configs', data)
}

export function updateAdminConfig(configKey, data) {
  return request.put(`/admin/settings/configs/${encodeURIComponent(configKey)}`, data)
}

export function deleteAdminConfig(id) {
  return request.delete(`/admin/settings/configs/${id}`)
}
