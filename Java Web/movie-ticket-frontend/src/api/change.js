import request from './request'

export function getChangeableSchedules(orderNo) {
  return request.get('/changes/options', { params: { orderNo } })
}

export function getMyChanges(params) {
  return request.get('/changes', { params })
}

export function applyChange(data) {
  return request.post('/changes', data)
}
