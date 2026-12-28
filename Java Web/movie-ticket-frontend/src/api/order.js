import request from '@/api/request'

export function getCinemas() {
  return request.get('/cinemas')
}

export function getSchedules(params) {
  return request.get('/schedules', { params })
}

export function getSeatMap(scheduleId) {
  return request.get(`/schedules/${scheduleId}/seats`)
}

export function lockSeats(scheduleId, seatIds) {
  return request.post(`/schedules/${scheduleId}/seats/lock`, { seatIds })
}

export function createOrder(data) {
  return request.post('/orders', data)
}

export function getOrders(params) {
  return request.get('/orders', { params })
}

export function getOrderDetail(orderNo) {
  return request.get(`/orders/${orderNo}`)
}

export function cancelOrder(orderNo) {
  return request.post(`/orders/${orderNo}/cancel`)
}

export function mockPay(orderNo, simulateFail = false) {
  return request.post('/payments/mock', { orderNo, simulateFail })
}

export function applyRefund(orderNo, reason) {
  return request.post('/refunds/apply', { orderNo, reason })
}

export function getRefunds(params) {
  return request.get('/refunds', { params })
}
